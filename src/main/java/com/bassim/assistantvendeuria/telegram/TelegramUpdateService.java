package com.bassim.assistantvendeuria.telegram;

import com.bassim.assistantvendeuria.ai.AiService;
import com.bassim.assistantvendeuria.dto.MessageRequestDTO;
import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.TelegramUpdateLog;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.repositories.TelegramUpdateLogRepository;
import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.CustomerService;
import com.bassim.assistantvendeuria.services.MessageService;
import com.bassim.assistantvendeuria.telegram.dto.TelegramCallbackQuery;
import com.bassim.assistantvendeuria.telegram.dto.TelegramChat;
import com.bassim.assistantvendeuria.telegram.dto.TelegramMessage;
import com.bassim.assistantvendeuria.telegram.dto.TelegramUpdate;
import com.bassim.assistantvendeuria.telegram.dto.TelegramUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * Traite les updates Telegram : identification du client, rattachement a la
 * conversation, enregistrement du message et reponse de secours.
 */
@Service
public class TelegramUpdateService {

    private static final Logger log = LoggerFactory.getLogger(TelegramUpdateService.class);

    private final CustomerService customerService;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final TelegramUpdateLogRepository updateLogRepository;
    private final TelegramBotClient botClient;
    private final TelegramProperties properties;
    private final AiService aiService;
    private final AssistantSettingsService settingsService;

    public TelegramUpdateService(CustomerService customerService,
                                 ConversationService conversationService,
                                 MessageService messageService,
                                 TelegramUpdateLogRepository updateLogRepository,
                                 TelegramBotClient botClient,
                                 TelegramProperties properties,
                                 AiService aiService,
                                 AssistantSettingsService settingsService) {
        this.customerService = customerService;
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.updateLogRepository = updateLogRepository;
        this.botClient = botClient;
        this.properties = properties;
        this.aiService = aiService;
        this.settingsService = settingsService;
    }

    public void handle(TelegramUpdate update) {
        if (update == null || update.updateId() == null) {
            log.warn("Update Telegram ignore : update_id absent");
            return;
        }
        try {
            // Marque l'update avant traitement pour absorber les retries Telegram
            // quand le traitement IA depasse le timeout webhook.
            updateLogRepository.saveAndFlush(new TelegramUpdateLog(null, update.updateId(), LocalDateTime.now()));
        } catch (DataIntegrityViolationException duplicate) {
            log.info("Update Telegram {} deja traite, ignore", update.updateId());
            return;
        }

        if (update.message() != null) {
            handleMessage(update.message());
        } else if (update.callbackQuery() != null) {
            handleCallbackQuery(update.callbackQuery());
        } else {
            log.debug("Update Telegram {} sans message ni callback, ignore", update.updateId());
        }
    }

    private void handleMessage(TelegramMessage message) {
        if (message.chat() == null || message.chat().id() == null) {
            log.warn("Message Telegram ignore : chat absent");
            return;
        }
        if (message.from() != null && Boolean.TRUE.equals(message.from().isBot())) {
            return;
        }

        Customer customer = customerService.getOrCreateFromTelegram(
                String.valueOf(message.chat().id()),
                username(message.from(), message.chat()),
                displayName(message.from(), message.chat())
        );
        Conversation conversation = conversationService.getOrCreateOpenConversation(customer.getId());

        MessageType messageType = messageType(message);
        String content = content(message, messageType);
        messageService.add(conversation.getId(), new MessageRequestDTO(
                SenderType.CUSTOMER,
                messageType,
                content,
                message.messageId()
        ), null);
        log.info("Message Telegram {} enregistre dans la conversation {}",
                message.messageId(), conversation.getId());

        if (conversation.getStatus() != ConversationStatus.AI_ACTIVE) {
            log.debug("Conversation {} en statut {}, pas de reponse automatique",
                    conversation.getId(), conversation.getStatus());
            return;
        }

        String command = command(message.text());
        if (command != null) {
            handleCommand(command, conversation, customer);
            return;
        }

        String reply = null;
        if (messageType == MessageType.TEXT) {
            reply = aiService.reply(conversation.getId(), customer.getId()).orElse(null);
        }
        if (!StringUtils.hasText(reply)) {
            if (messageType != MessageType.TEXT) {
                reply = properties.getBot().getUnsupportedMessage();
            } else if (aiService.isEnabled()) {
                reply = settingsService.current().fallbackMessage();
            } else {
                reply = properties.getBot().getDefaultReply();
            }
        }
        sendAutomaticReply(conversation, customer, reply);
    }

    private void handleCommand(String command, Conversation conversation, Customer customer) {
        String reply = switch (command) {
            case "/start" -> properties.getBot().getWelcomeMessage();
            case "/help" -> properties.getBot().getHelpMessage();
            default -> "Commande inconnue. Utilisez /help pour afficher les commandes disponibles.";
        };
        sendAutomaticReply(conversation, customer, reply);
    }

    private void handleCallbackQuery(TelegramCallbackQuery callbackQuery) {
        if (StringUtils.hasText(callbackQuery.id())) {
            botClient.answerCallbackQuery(callbackQuery.id(), null);
        }
        log.debug("Callback Telegram recu : {}", callbackQuery.data());
    }

    private void sendAutomaticReply(Conversation conversation, Customer customer, String text) {
        if (!StringUtils.hasText(text) || !botClient.isConfigured()) {
            return;
        }
        String chatId = customer.getTelegramChatId();
        if (!StringUtils.hasText(chatId)) {
            return;
        }

        try {
            botClient.sendText(chatId, text);
        } catch (TelegramApiException ex) {
            // Un echec d'envoi ne doit pas annuler l'enregistrement du message client
            // ni provoquer un rejeu infini de l'update par Telegram.
            log.warn("Envoi Telegram impossible pour le chat {} : {}", chatId, ex.getMessage());
            return;
        }
        messageService.add(conversation.getId(), new MessageRequestDTO(
                SenderType.AI,
                MessageType.TEXT,
                text,
                null
        ), null);
    }

    private String command(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String trimmed = text.trim();
        if (!trimmed.startsWith("/")) {
            return null;
        }
        int space = trimmed.indexOf(' ');
        String command = space >= 0 ? trimmed.substring(0, space) : trimmed;
        int botSuffix = command.indexOf('@');
        return botSuffix > 0 ? command.substring(0, botSuffix) : command;
    }

    private MessageType messageType(TelegramMessage message) {
        if (message.photo() != null || message.sticker() != null) {
            return MessageType.IMAGE;
        }
        if (message.voice() != null || message.audio() != null) {
            return MessageType.AUDIO;
        }
        if (message.document() != null || message.video() != null) {
            return MessageType.DOCUMENT;
        }
        return MessageType.TEXT;
    }

    private String content(TelegramMessage message, MessageType messageType) {
        if (StringUtils.hasText(message.text())) {
            return message.text().trim();
        }
        if (StringUtils.hasText(message.caption())) {
            return message.caption().trim();
        }
        return switch (messageType) {
            case IMAGE -> "[Image]";
            case AUDIO -> "[Audio]";
            case DOCUMENT -> "[Document]";
            default -> "[Message]";
        };
    }

    private String username(TelegramUser user, TelegramChat chat) {
        if (user != null && StringUtils.hasText(user.username())) {
            return user.username();
        }
        return chat != null && StringUtils.hasText(chat.username()) ? chat.username() : null;
    }

    private String displayName(TelegramUser user, TelegramChat chat) {
        if (user != null) {
            String name = join(user.firstName(), user.lastName());
            if (StringUtils.hasText(name)) {
                return name;
            }
            if (StringUtils.hasText(user.username())) {
                return user.username();
            }
        }
        if (chat != null) {
            if (StringUtils.hasText(chat.title())) {
                return chat.title();
            }
            String name = join(chat.firstName(), chat.lastName());
            if (StringUtils.hasText(name)) {
                return name;
            }
            if (StringUtils.hasText(chat.username())) {
                return chat.username();
            }
        }
        return "Client Telegram";
    }

    private String join(String firstName, String lastName) {
        String first = StringUtils.hasText(firstName) ? firstName.trim() : "";
        String last = StringUtils.hasText(lastName) ? lastName.trim() : "";
        return (first + " " + last).trim();
    }
}
