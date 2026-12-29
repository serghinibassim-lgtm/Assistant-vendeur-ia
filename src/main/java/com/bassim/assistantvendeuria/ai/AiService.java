package com.bassim.assistantvendeuria.ai;

import com.bassim.assistantvendeuria.dto.MessageResponseDTO;
import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import com.bassim.assistantvendeuria.services.CategoryService;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.MessageService;
import com.bassim.assistantvendeuria.services.OrderService;
import com.bassim.assistantvendeuria.services.ProductService;
import com.bassim.assistantvendeuria.services.StockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Orchestration des reponses de l'assistant IA.
 *
 * Le modele recoit l'historique recent de la conversation et des outils
 * limites au client courant. Toute erreur (cle absente, quota, timeout)
 * retourne un Optional vide : l'appelant envoie alors une reponse de secours.
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private static final Pattern ORDER_NUMBER_PATTERN =
            Pattern.compile("\\bord[-\\u2010-\\u2015\\s]+[a-z0-9]{5,}\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern ORDER_CLAIM_PATTERN = Pattern.compile(
            "(commande\\s+(?:est\\s+|a\\s+(?:bien\\s+)?ete\\s+)?(?:bien\\s+)?(?:confirmee?|creee?|enregistree?|validee?|passee?)"
                    + "|(?:j'ai|j’ai)\\s+(?:bien\\s+)?confirme[^.\\n]{0,20}commande"
                    + "|confirmation\\s+(?:reussie|validee|acceptee)"
                    + "|order\\s+(?:has been\\s+|is\\s+)?(?:confirmed|created|placed)"
                    + "|(?:تم|تمت)[^\\n.!?]{0,10}(?:تاكيد|تسجيل|انشاء)[^\\n.!?]{0,10}(?:الطلب|طلب)"
                    + "|تاكيد\\s+الطلب)");

    static boolean isUnverifiedOrderConfirmation(String answer, boolean orderConfirmed,
                                                 boolean orderNumberAuthorized) {
        if (!StringUtils.hasText(answer)) {
            return false;
        }
        String normalized = stripAccents(answer).toLowerCase(Locale.ROOT);
        if (!orderNumberAuthorized && ORDER_NUMBER_PATTERN.matcher(normalized).find()) {
            return true;
        }
        return !orderConfirmed && ORDER_CLAIM_PATTERN.matcher(normalized).find();
    }

    private static String stripAccents(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private final MessageService messageService;
    private final ProductService productService;
    private final StockService stockService;
    private final CategoryService categoryService;
    private final OrderService orderService;
    private final ConversationService conversationService;
    private final PendingOrderService pendingOrderService;
    private final AssistantSettingsService settingsService;

    private volatile ChatClient chatClient;
    private volatile boolean chatClientResolved;

    public AiService(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
                     MessageService messageService,
                     ProductService productService,
                     StockService stockService,
                     CategoryService categoryService,
                     OrderService orderService,
                     ConversationService conversationService,
                     PendingOrderService pendingOrderService,
                     AssistantSettingsService settingsService) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.messageService = messageService;
        this.productService = productService;
        this.stockService = stockService;
        this.categoryService = categoryService;
        this.orderService = orderService;
        this.conversationService = conversationService;
        this.pendingOrderService = pendingOrderService;
        this.settingsService = settingsService;
    }

    public boolean isEnabled() {
        return settingsService.current().enabled() && resolveChatClient() != null;
    }

    /**
     * Genere une reponse pour le dernier message client de la conversation.
     * Le message client doit avoir ete enregistre avant l'appel.
     */
    public Optional<String> reply(Long conversationId, Long customerId) {
        AssistantSettingsService.RuntimeSettings settings = settingsService.current();
        if (!settings.enabled()) {
            log.debug("Assistant IA desactive par configuration");
            return Optional.empty();
        }
        ChatClient chatClient = resolveChatClient();
        if (chatClient == null) {
            log.warn("Assistant IA indisponible : aucun modele Spring AI configure "
                    + "(verifier la cle API du fournisseur IA)");
            return Optional.empty();
        }

        List<Message> messages = buildMessages(conversationId, settings);
        if (messages.size() <= 1) {
            log.debug("Pas de message client a traiter pour la conversation {}", conversationId);
            return Optional.empty();
        }

        try {
            SalesTools tools = new SalesTools(
                    conversationId,
                    customerId,
                    productService,
                    stockService,
                    categoryService,
                    orderService,
                    conversationService,
                    messageService,
                    pendingOrderService,
                    settings
            );

            String answer = chatClient.prompt()
                    .messages(messages)
                    .tools(tools)
                    .call()
                    .content();

            if (!StringUtils.hasText(answer)) {
                log.warn("Le modele IA a retourne une reponse vide pour la conversation {}", conversationId);
                return Optional.empty();
            }
            String finalAnswer = answer.trim();
            if (isUnverifiedOrderConfirmation(finalAnswer,
                    tools.isOrderConfirmed(), tools.isOrderNumberAuthorized())) {
                log.warn("Reponse IA bloquee : commande/numero de commande non verifie par un outil "
                        + "(conversation {})", conversationId);
                return Optional.of(settings.fallbackMessage());
            }
            return Optional.of(finalAnswer);
        } catch (RuntimeException ex) {
            log.warn("Echec de l'appel IA pour la conversation {} : {}", conversationId, ex.getMessage());
            log.debug("Detail de l'erreur IA", ex);
            return Optional.empty();
        }
    }

    private ChatClient resolveChatClient() {
        if (!chatClientResolved) {
            synchronized (this) {
                if (!chatClientResolved) {
                    ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
                    if (builder != null) {
                        chatClient = builder.build();
                    }
                    chatClientResolved = true;
                }
            }
        }
        return chatClient;
    }

    List<Message> buildMessages(Long conversationId, AssistantSettingsService.RuntimeSettings settings) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(settings.systemPrompt()));

        List<MessageResponseDTO> history = messageService.findByConversationId(conversationId);
        int limit = Math.max(1, settings.historyLimit());
        int from = Math.max(0, history.size() - limit);
        for (MessageResponseDTO message : history.subList(from, history.size())) {
            if (!StringUtils.hasText(message.content())) {
                continue;
            }
            switch (message.senderType()) {
                case CUSTOMER -> append(messages, new UserMessage(message.content()));
                case AI -> append(messages, new AssistantMessage(message.content()));
                case HUMAN -> append(messages, new UserMessage("[Vendeur humain] " + message.content()));
                case SYSTEM -> {
                    // Les messages systeme internes ne sont pas envoyes au modele.
                }
            }
        }
        return messages;
    }

    /**
     * Fusionne deux messages consecutifs du meme role : Gemini attend
     * generalement une alternance user/model dans l'historique.
     */
    private void append(List<Message> messages, Message message) {
        Message last = messages.isEmpty() ? null : messages.get(messages.size() - 1);
        if (last != null && sameRole(last, message)) {
            String merged = text(last) + "\n" + text(message);
            messages.set(messages.size() - 1, message instanceof AssistantMessage
                    ? new AssistantMessage(merged)
                    : new UserMessage(merged));
            return;
        }
        messages.add(message);
    }

    private boolean sameRole(Message first, Message second) {
        return (first instanceof UserMessage && second instanceof UserMessage)
                || (first instanceof AssistantMessage && second instanceof AssistantMessage);
    }

    private String text(Message message) {
        if (message instanceof AssistantMessage assistant) {
            return assistant.getText();
        }
        if (message instanceof UserMessage user) {
            return user.getText();
        }
        return "";
    }
}
