package com.bassim.assistantvendeuria.telegram;

/**
 * Erreur d'appel a l'API Telegram (reseau, 4xx, 5xx apres retries).
 */
public class TelegramApiException extends RuntimeException {

    public TelegramApiException(String message) {
        super(message);
    }

    public TelegramApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
