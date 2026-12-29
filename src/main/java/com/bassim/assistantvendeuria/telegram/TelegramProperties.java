package com.bassim.assistantvendeuria.telegram;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "telegram")
@Getter
@Setter
public class TelegramProperties {

    private final Bot bot = new Bot();
    private final Webhook webhook = new Webhook();
    private final Polling polling = new Polling();

    @Getter
    @Setter
    public static class Polling {
        /**
         * Mode long polling (getUpdates) : pratique en local, ne necessite
         * aucun tunnel HTTPS ni webhook public.
         */
        private boolean enabled = false;
        /** Duree du long polling cote Telegram (secondes). */
        private int timeoutSeconds = 5;
        /** Pause avant de retenter apres une erreur reseau/API. */
        private long errorBackoffMs = 3000;
    }

    @Getter
    @Setter
    public static class Bot {
        /** Token fourni par @BotFather. Vide = integration desactivee. */
        private String token = "";
        private String username = "";
        private String apiUrl = "https://api.telegram.org";
        private String welcomeMessage =
                "Bonjour ! Bienvenue chez notre boutique. Posez-moi votre question sur nos produits.";
        private String helpMessage =
                "Envoyez-moi le nom d'un produit, une categorie ou votre budget, et je vous aiderai a trouver le bon article.";
        private String defaultReply =
                "Merci pour votre message. Notre assistant vous repondra des que possible.";
        private String unsupportedMessage =
                "Je ne peux traiter que les messages texte pour le moment.";
        /** Limite officielle Telegram : 4096 caracteres par message. */
        private int maxMessageLength = 4096;
        /** Nombre total de tentatives (1 = pas de retry). */
        private int maxAttempts = 3;
        private long retryBackoffMs = 500;
    }

    @Getter
    @Setter
    public static class Webhook {
        /**
         * Secret envoye par Telegram dans X-Telegram-Bot-Api-Secret-Token.
         * Format Telegram : 1 a 256 caracteres parmi A-Z, a-z, 0-9, _ et -.
         */
        private String secret = "";
        /** URL HTTPS publique du webhook, ex: https://mon-domaine/api/telegram/webhook. */
        private String url = "";
        private boolean autoRegister = false;
    }
}
