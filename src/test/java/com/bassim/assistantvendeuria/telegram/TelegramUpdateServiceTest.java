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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelegramUpdateServiceTest {

    @Mock
    private CustomerService customerService;

    @Mock
    private ConversationService conversationService;

    @Mock
    private MessageService messageService;

    @Mock
    private TelegramUpdateLogRepository updateLogRepository;

    @Mock
    private TelegramBotClient botClient;

    @Mock
    private AiService aiService;

    @Mock
    private AssistantSettingsService settingsService;

    private TelegramProperties properties;
    private TelegramUpdateService service;

    @BeforeEach
    void setUp() {
        properties = new TelegramProperties();
        properties.getBot().setWelcomeMessage("Bienvenue");
        properties.getBot().setHelpMessage("Aide");
        properties.getBot().setDefaultReply("Merci");
        properties.getBot().setUnsupportedMessage("Texte uniquement");
        service = new TelegramUpdateService(
                customerService,
                conversationService,
                messageService,
                updateLogRepository,
                botClient,
                properties,
                aiService,
                settingsService
        );
    }

    @Test
    void startCommandCreatesCustomerConversationAndSendsWelcome() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);

        service.handle(textUpdate(1L, 555L, "/start"));

        ArgumentCaptor<MessageRequestDTO> messages = ArgumentCaptor.forClass(MessageRequestDTO.class);
        verify(messageService, times(2)).add(eq(9L), messages.capture(), isNull());
        assertThat(messages.getAllValues())
                .extracting(MessageRequestDTO::senderType)
                .containsExactly(SenderType.CUSTOMER, SenderType.AI);
        assertThat(messages.getAllValues().get(0).content()).isEqualTo("/start");
        assertThat(messages.getAllValues().get(1).content()).isEqualTo("Bienvenue");
        verify(botClient).sendText("555", "Bienvenue");
        verify(updateLogRepository).saveAndFlush(any(TelegramUpdateLog.class));
    }

    @Test
    void commandWithBotSuffixIsRecognized() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);

        service.handle(textUpdate(2L, 555L, "/help@AssistantVendeurBot"));

        verify(botClient).sendText("555", "Aide");
    }

    @Test
    void duplicateUpdateIsIgnored() {
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(updateLogRepository).saveAndFlush(any(TelegramUpdateLog.class));

        service.handle(textUpdate(1L, 555L, "/start"));

        verifyNoInteractions(customerService, conversationService, messageService, botClient);
        verify(updateLogRepository).saveAndFlush(any(TelegramUpdateLog.class));
    }

    @Test
    void humanActiveConversationDoesNotSendAutomaticReply() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.HUMAN_ACTIVE));

        service.handle(textUpdate(3L, 555L, "Bonjour"));

        verify(messageService).add(eq(9L), any(MessageRequestDTO.class), isNull());
        verify(botClient, never()).sendText(anyString(), anyString());
        verify(updateLogRepository).saveAndFlush(any(TelegramUpdateLog.class));
    }

    @Test
    void nonTextMessageIsStoredWithMediaTypeAndAnswered() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);

        TelegramMessage message = new TelegramMessage(
                14L,
                new TelegramUser(555L, false, "Amira", "Ben", "amira", "fr"),
                new TelegramChat(555L, "private", null, "amira", "Amira", "Ben"),
                1700000000,
                null,
                null,
                List.of("photo-file-id"),
                null,
                null,
                null,
                null,
                null
        );
        service.handle(new TelegramUpdate(4L, message, null));

        ArgumentCaptor<MessageRequestDTO> messages = ArgumentCaptor.forClass(MessageRequestDTO.class);
        verify(messageService, times(2)).add(eq(9L), messages.capture(), isNull());
        assertThat(messages.getAllValues().get(0).messageType()).isEqualTo(MessageType.IMAGE);
        assertThat(messages.getAllValues().get(0).content()).isEqualTo("[Image]");
        verify(botClient).sendText("555", "Texte uniquement");
    }

    @Test
    void callbackQueryIsAcknowledged() {
        TelegramUser from = new TelegramUser(555L, false, "Amira", "Ben", "amira", "fr");
        TelegramUpdate update = new TelegramUpdate(
                5L,
                null,
                new TelegramCallbackQuery("callback-1", from, null, "action")
        );

        service.handle(update);

        verify(botClient).answerCallbackQuery("callback-1", null);
        verify(updateLogRepository).saveAndFlush(any(TelegramUpdateLog.class));
        verifyNoInteractions(customerService, conversationService, messageService);
    }

    @Test
    void replyFailureDoesNotPropagateAndKeepsCustomerMessage() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);
        when(botClient.sendText("555", "Merci"))
                .thenThrow(new TelegramApiException("Echec Telegram (sendMessage) : HTTP 400"));

        service.handle(textUpdate(6L, 555L, "Bonjour"));

        // Le message client est enregistre, la reponse IA ne l'est pas, l'update est journalise.
        verify(messageService, times(1)).add(eq(9L), any(MessageRequestDTO.class), isNull());
        verify(updateLogRepository).saveAndFlush(any(TelegramUpdateLog.class));
    }

    @Test
    void aiReplyIsSentAndStoredWhenAvailable() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);
        when(aiService.reply(9L, 7L)).thenReturn(Optional.of("Voici nos iPhone disponibles."));

        service.handle(textUpdate(7L, 555L, "Je cherche un iPhone"));

        ArgumentCaptor<MessageRequestDTO> messages = ArgumentCaptor.forClass(MessageRequestDTO.class);
        verify(messageService, times(2)).add(eq(9L), messages.capture(), isNull());
        assertThat(messages.getAllValues().get(1).senderType()).isEqualTo(SenderType.AI);
        assertThat(messages.getAllValues().get(1).content()).isEqualTo("Voici nos iPhone disponibles.");
        verify(botClient).sendText("555", "Voici nos iPhone disponibles.");
    }

    @Test
    void aiFailureFallsBackToDefaultReply() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);
        when(aiService.reply(9L, 7L)).thenReturn(Optional.empty());

        service.handle(textUpdate(8L, 555L, "Bonjour"));

        verify(botClient).sendText("555", "Merci");
    }

    @Test
    void aiFailureUsesConfiguredFallbackWhenAiEnabled() {
        when(customerService.getOrCreateFromTelegram("555", "amira", "Amira Ben"))
                .thenReturn(customer(7L, "555"));
        when(conversationService.getOrCreateOpenConversation(7L))
                .thenReturn(conversation(9L, ConversationStatus.AI_ACTIVE));
        when(botClient.isConfigured()).thenReturn(true);
        when(aiService.isEnabled()).thenReturn(true);
        when(aiService.reply(9L, 7L)).thenReturn(Optional.empty());
        when(settingsService.current()).thenReturn(
                new AssistantSettingsService.RuntimeSettings(true, "prompt", "Fallback configure", 20, 8, 30));

        service.handle(textUpdate(9L, 555L, "Bonjour"));

        verify(botClient).sendText("555", "Fallback configure");
    }

    private TelegramUpdate textUpdate(Long updateId, Long chatId, String text) {
        TelegramMessage message = new TelegramMessage(
                100L + updateId,
                new TelegramUser(chatId, false, "Amira", "Ben", "amira", "fr"),
                new TelegramChat(chatId, "private", null, "amira", "Amira", "Ben"),
                1700000000,
                text,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
        return new TelegramUpdate(updateId, message, null);
    }

    private Customer customer(Long id, String telegramChatId) {
        Customer customer = new Customer();
        customer.setId(id);
        customer.setTelegramChatId(telegramChatId);
        customer.setFullName("Amira Ben");
        return customer;
    }

    private Conversation conversation(Long id, ConversationStatus status) {
        Conversation conversation = new Conversation();
        conversation.setId(id);
        conversation.setStatus(status);
        return conversation;
    }
}
