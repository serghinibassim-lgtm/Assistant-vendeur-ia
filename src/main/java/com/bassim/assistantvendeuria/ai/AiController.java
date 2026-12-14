package com.bassim.assistantvendeuria.ai;

import com.bassim.assistantvendeuria.dto.ConversationResponseDTO;
import com.bassim.assistantvendeuria.dto.MessageRequestDTO;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.MessageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

/**
 * Endpoints de diagnostic / test manuel de l'assistant IA.
 * Proteges par la configuration de securite (tout utilisateur authentifie).
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final Environment environment;

    public AiController(AiService aiService,
                        ConversationService conversationService,
                        MessageService messageService,
                        Environment environment) {
        this.aiService = aiService;
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.environment = environment;
    }

    @GetMapping("/status")
    public ResponseEntity<AiStatus> status() {
        String provider = resolveProvider();
        return ResponseEntity.ok(new AiStatus(aiService.isEnabled(), resolveModel(provider), provider));
    }

    @PostMapping("/reply")
    public ResponseEntity<?> reply(@Valid @RequestBody AiReplyRequest request) {
        ConversationResponseDTO conversation = conversationService.findById(request.conversationId());

        if (StringUtils.hasText(request.message())) {
            messageService.add(request.conversationId(), new MessageRequestDTO(
                    SenderType.CUSTOMER,
                    MessageType.TEXT,
                    request.message().trim(),
                    null
            ), null);
        }

        Optional<String> reply = aiService.reply(conversation.id(), conversation.customerId());
        if (reply.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Assistant IA indisponible ou reponse vide"));
        }

        messageService.add(conversation.id(), new MessageRequestDTO(
                SenderType.AI,
                MessageType.TEXT,
                reply.get(),
                null
        ), null);

        return ResponseEntity.ok(new AiReplyResponse(conversation.id(), reply.get()));
    }

    private String resolveProvider() {
        String selected = environment.getProperty("spring.ai.model.chat");
        if (StringUtils.hasText(selected) && !"none".equals(selected)) {
            return selected;
        }
        if (StringUtils.hasText(environment.getProperty("spring.ai.openai.api-key"))) {
            return "openai";
        }
        if (StringUtils.hasText(environment.getProperty("spring.ai.google.genai.api-key"))
                || StringUtils.hasText(environment.getProperty("spring.ai.google.genai.project-id"))) {
            return "google-genai";
        }
        return "none";
    }

    private String resolveModel(String provider) {
        if ("openai".equals(provider)) {
            return environment.getProperty("spring.ai.openai.chat.options.model",
                    environment.getProperty("spring.ai.openai.chat.model", "unknown"));
        }
        if ("google-genai".equals(provider)) {
            return environment.getProperty("spring.ai.google.genai.chat.model", "unknown");
        }
        return "none";
    }

    public record AiStatus(boolean enabled, String model, String provider) {
    }

    public record AiReplyRequest(@NotNull Long conversationId, String message) {
    }

    public record AiReplyResponse(Long conversationId, String reply) {
    }
}
