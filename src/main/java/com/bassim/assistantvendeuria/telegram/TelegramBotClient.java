package com.bassim.assistantvendeuria.telegram;

import com.bassim.assistantvendeuria.telegram.dto.AnswerCallbackQueryRequest;
import com.bassim.assistantvendeuria.telegram.dto.InlineKeyboardMarkup;
import com.bassim.assistantvendeuria.telegram.dto.SendMessageRequest;
import com.bassim.assistantvendeuria.telegram.dto.SetWebhookRequest;
import com.bassim.assistantvendeuria.telegram.dto.TelegramApiResponse;
import com.bassim.assistantvendeuria.telegram.dto.TelegramSentMessage;
import com.bassim.assistantvendeuria.telegram.dto.TelegramUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Client minimal de l'API Telegram Bot.
 * Le token n'est jamais journalise.
 */
@Component
public class TelegramBotClient {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotClient.class);

    private final RestClient restClient;
    private final TelegramProperties properties;
    private final ObjectMapper objectMapper;

    public TelegramBotClient(RestClient.Builder restClientBuilder,
                             TelegramProperties properties,
                             ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClientBuilder
                .baseUrl(stripTrailingSlash(properties.getBot().getApiUrl()))
                .build();
    }

    public boolean isConfigured() {
        return StringUtils.hasText(properties.getBot().getToken());
    }

    public List<Long> sendText(String chatId, String text) {
        return sendText(chatId, text, null);
    }

    public List<Long> sendText(String chatId, String text, InlineKeyboardMarkup keyboard) {
        if (!isConfigured()) {
            log.warn("Token Telegram absent : message non envoye");
            return List.of();
        }
        if (!StringUtils.hasText(chatId) || !StringUtils.hasText(text)) {
            return List.of();
        }

        List<String> chunks = splitMessage(text);
        List<Long> sentMessageIds = new ArrayList<>();
        for (int index = 0; index < chunks.size(); index++) {
            InlineKeyboardMarkup replyMarkup = index == chunks.size() - 1 ? keyboard : null;
            SendMessageRequest request = new SendMessageRequest(
                    chatId,
                    chunks.get(index),
                    null,
                    true,
                    replyMarkup
            );
            sendMessage(request).ifPresent(sentMessageIds::add);
        }
        return sentMessageIds;
    }

    public void answerCallbackQuery(String callbackQueryId, String text) {
        if (!isConfigured() || !StringUtils.hasText(callbackQueryId)) {
            return;
        }
        AnswerCallbackQueryRequest request = new AnswerCallbackQueryRequest(callbackQueryId, text, false);
        executeWithRetry("answerCallbackQuery", () -> restClient.post()
                .uri(URI.create(endpoint("answerCallbackQuery")))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(new ParameterizedTypeReference<TelegramApiResponse<Boolean>>() {}));
    }

    /**
     * Long polling : recupere les updates en attente (bloque jusqu'a timeoutSeconds).
     */
    public List<TelegramUpdate> getUpdates(Long offset, int timeoutSeconds) {
        if (!isConfigured()) {
            return List.of();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (offset != null && offset > 0) {
            body.put("offset", offset);
        }
        body.put("timeout", Math.max(0, timeoutSeconds));
        body.put("allowed_updates", List.of("message", "callback_query"));

        List<TelegramUpdate> updates = executeWithRetry("getUpdates", () -> restClient.post()
                .uri(URI.create(endpoint("getUpdates")))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<TelegramApiResponse<List<TelegramUpdate>>>() {}));
        return updates != null ? updates : List.of();
    }

    /**
     * Desactive le webhook pour pouvoir utiliser getUpdates (long polling).
     */
    public void deleteWebhook() {
        if (!isConfigured()) {
            return;
        }
        executeWithRetry("deleteWebhook", () -> restClient.post()
                .uri(URI.create(endpoint("deleteWebhook")))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("drop_pending_updates", false))
                .retrieve()
                .body(new ParameterizedTypeReference<TelegramApiResponse<Boolean>>() {}));
    }

    public void setWebhook(String url, String secretToken) {
        if (!isConfigured()) {
            throw new TelegramApiException("Token Telegram absent : impossible d'enregistrer le webhook");
        }
        if (!StringUtils.hasText(url)) {
            throw new TelegramApiException("URL de webhook Telegram absente");
        }
        SetWebhookRequest request = new SetWebhookRequest(
                url,
                StringUtils.hasText(secretToken) ? secretToken : null,
                List.of("message", "callback_query")
        );
        executeWithRetry("setWebhook", () -> restClient.post()
                .uri(URI.create(endpoint("setWebhook")))
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(new ParameterizedTypeReference<TelegramApiResponse<Boolean>>() {}));
    }

    /**
     * Decoupe un texte en morceaux de taille maximale en respectant les limites
     * de l'API Telegram (4096 caracteres), les sauts de ligne et les espaces.
     */
    public List<String> splitMessage(String text) {
        if (!StringUtils.hasText(text)) {
            return List.of();
        }
        int maxLength = Math.max(1, properties.getBot().getMaxMessageLength());
        List<String> chunks = new ArrayList<>();
        String remaining = text;

        while (remaining.codePointCount(0, remaining.length()) > maxLength) {
            int hardEnd = remaining.offsetByCodePoints(0, maxLength);
            int breakAt = remaining.lastIndexOf('\n', hardEnd - 1);
            if (breakAt < maxLength / 2) {
                breakAt = remaining.lastIndexOf(' ', hardEnd - 1);
            }
            if (breakAt <= 0) {
                breakAt = hardEnd;
            }

            String chunk = remaining.substring(0, breakAt).stripTrailing();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }
            remaining = remaining.substring(breakAt).stripLeading();
        }

        if (!remaining.isEmpty()) {
            chunks.add(remaining);
        }
        return chunks;
    }

    private Optional<Long> sendMessage(SendMessageRequest request) {
        TelegramSentMessage sentMessage = executeWithRetry("sendMessage",
                () -> restClient.post()
                        .uri(URI.create(endpoint("sendMessage")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(new ParameterizedTypeReference<TelegramApiResponse<TelegramSentMessage>>() {}));

        return sentMessage != null ? Optional.ofNullable(sentMessage.messageId()) : Optional.empty();
    }

    private <T> T executeWithRetry(String action, Supplier<TelegramApiResponse<T>> call) {
        int maxAttempts = Math.max(1, properties.getBot().getMaxAttempts());

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                TelegramApiResponse<T> response = call.get();
                if (response != null && response.ok()) {
                    return response.result();
                }
                if (response != null && isRetryableError(response.errorCode()) && attempt < maxAttempts) {
                    sleepBeforeRetry(attempt, retryAfterSeconds(response));
                    continue;
                }
                String description = response != null && StringUtils.hasText(response.description())
                        ? response.description()
                        : "reponse Telegram invalide";
                throw new TelegramApiException("Echec Telegram (" + action + ") : " + description);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                TelegramApiException failure = new TelegramApiException(
                        "Echec Telegram (" + action + ") : HTTP " + status
                                + descriptionSuffix(ex.getResponseBodyAsString()));
                if (isRetryableStatus(status) && attempt < maxAttempts) {
                    sleepBeforeRetry(attempt, retryAfterSeconds(ex));
                    continue;
                }
                throw failure;
            } catch (ResourceAccessException ex) {
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt, null);
                    continue;
                }
                throw new TelegramApiException(
                        "Echec reseau lors de l'appel Telegram (" + action + ")");
            }
        }

        throw new TelegramApiException("Echec Telegram (" + action + ") apres " + maxAttempts + " tentatives");
    }

    private boolean isRetryableStatus(int status) {
        return status == 429 || status >= 500;
    }

    private boolean isRetryableError(Integer errorCode) {
        return errorCode != null && isRetryableStatus(errorCode);
    }

    private void sleepBeforeRetry(int attempt, Integer retryAfterSeconds) {
        long delay = retryAfterSeconds != null
                ? retryAfterSeconds * 1000L
                : Math.max(0L, properties.getBot().getRetryBackoffMs()) * attempt;
        delay = Math.min(delay, 10_000L);
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new TelegramApiException("Appel Telegram interrompu pendant l'attente de retry");
        }
    }

    private Integer retryAfterSeconds(RestClientResponseException ex) {
        return retryAfterSeconds(ex.getResponseBodyAsString());
    }

    private Integer retryAfterSeconds(TelegramApiResponse<?> response) {
        return response.parameters() != null ? response.parameters().retryAfter() : null;
    }

    private Integer retryAfterSeconds(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode retryAfter = root.path("parameters").path("retry_after");
            return retryAfter.isMissingNode() || retryAfter.isNull() ? null : retryAfter.asInt(1);
        } catch (Exception ex) {
            return null;
        }
    }

    private String descriptionSuffix(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String description = root.path("description").asString(null);
            return StringUtils.hasText(description) ? " - " + description : "";
        } catch (Exception ex) {
            return "";
        }
    }

    private String endpoint(String method) {
        return stripTrailingSlash(properties.getBot().getApiUrl())
                + "/bot" + properties.getBot().getToken() + "/" + method;
    }

    private static String stripTrailingSlash(String value) {
        if (value == null) {
            return "https://api.telegram.org";
        }
        String trimmed = value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
