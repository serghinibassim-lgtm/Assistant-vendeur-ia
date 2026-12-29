package com.bassim.assistantvendeuria.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Enregistre automatiquement le webhook Telegram au demarrage si la
 * configuration le demande (telegram.webhook.auto-register=true).
 */
@Component
public class TelegramWebhookRegistrar implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TelegramWebhookRegistrar.class);

    private final TelegramBotClient botClient;
    private final TelegramProperties properties;

    public TelegramWebhookRegistrar(TelegramBotClient botClient, TelegramProperties properties) {
        this.botClient = botClient;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.getPolling().isEnabled()) {
            log.info("Mode long polling Telegram actif : enregistrement du webhook ignore");
            return;
        }
        TelegramProperties.Webhook webhook = properties.getWebhook();
        if (!webhook.isAutoRegister()) {
            return;
        }
        if (!botClient.isConfigured()) {
            log.warn("Webhook Telegram non enregistre : telegram.bot.token absent");
            return;
        }
        if (!StringUtils.hasText(webhook.getUrl())) {
            log.warn("Webhook Telegram non enregistre : telegram.webhook.url absent");
            return;
        }
        if (!StringUtils.hasText(webhook.getSecret())) {
            log.warn("Webhook Telegram non enregistre : telegram.webhook.secret absent");
            return;
        }

        try {
            botClient.setWebhook(webhook.getUrl(), webhook.getSecret());
            log.info("Webhook Telegram enregistre : {}", webhook.getUrl());
        } catch (TelegramApiException ex) {
            log.error("Echec de l'enregistrement du webhook Telegram : {}", ex.getMessage());
        }
    }
}
