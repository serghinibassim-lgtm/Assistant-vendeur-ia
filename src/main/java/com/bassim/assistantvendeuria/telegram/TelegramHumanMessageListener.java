package com.bassim.assistantvendeuria.telegram;

import com.bassim.assistantvendeuria.services.HumanMessageCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Livre au client Telegram les messages ecrits par un vendeur humain depuis
 * le dashboard. L'envoi a lieu apres le commit : une panne Telegram ne remet
 * pas en cause le message deja enregistre.
 */
@Component
public class TelegramHumanMessageListener {

    private static final Logger log = LoggerFactory.getLogger(TelegramHumanMessageListener.class);

    private final TelegramBotClient botClient;

    public TelegramHumanMessageListener(TelegramBotClient botClient) {
        this.botClient = botClient;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHumanMessage(HumanMessageCreatedEvent event) {
        if (!botClient.isConfigured()) {
            log.warn("Message humain non livre : bot Telegram non configure (conversation {})",
                    event.conversationId());
            return;
        }
        try {
            botClient.sendText(event.chatId(), event.content());
        } catch (RuntimeException ex) {
            log.warn("Envoi Telegram impossible pour le message humain de la conversation {} : {}",
                    event.conversationId(), ex.getMessage());
        }
    }
}
