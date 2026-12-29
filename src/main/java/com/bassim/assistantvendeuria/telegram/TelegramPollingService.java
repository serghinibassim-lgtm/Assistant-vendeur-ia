package com.bassim.assistantvendeuria.telegram;

import com.bassim.assistantvendeuria.telegram.dto.TelegramUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Mode long polling Telegram (getUpdates) : alternative au webhook HTTPS.
 * Active via {@code telegram.polling.enabled=true}. Le webhook est supprime
 * au demarrage pour eviter le conflit 409 entre webhook et getUpdates.
 */
@Component
public class TelegramPollingService implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(TelegramPollingService.class);

    private final TelegramBotClient botClient;
    private final TelegramUpdateService updateService;
    private final TelegramProperties properties;

    private volatile boolean running;
    private volatile Thread worker;

    public TelegramPollingService(TelegramBotClient botClient,
                                  TelegramUpdateService updateService,
                                  TelegramProperties properties) {
        this.botClient = botClient;
        this.updateService = updateService;
        this.properties = properties;
    }

    @Override
    public void start() {
        TelegramProperties.Polling polling = properties.getPolling();
        if (running || !polling.isEnabled()) {
            return;
        }
        if (!botClient.isConfigured()) {
            log.warn("Polling Telegram non demarre : telegram.bot.token absent");
            return;
        }

        try {
            botClient.deleteWebhook();
        } catch (TelegramApiException ex) {
            log.warn("Impossible de supprimer le webhook Telegram avant le polling : {}", ex.getMessage());
        }

        running = true;
        Thread thread = new Thread(this::pollLoop, "telegram-polling");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
        log.info("Polling Telegram demarre (timeout {}s)", polling.getTimeoutSeconds());
    }

    private void pollLoop() {
        long offset = 0;
        long backoff = Math.max(1000L, properties.getPolling().getErrorBackoffMs());
        while (running) {
            try {
                List<TelegramUpdate> updates = botClient.getUpdates(
                        offset,
                        properties.getPolling().getTimeoutSeconds()
                );
                for (TelegramUpdate update : updates) {
                    if (!running) {
                        break;
                    }
                    if (update.updateId() != null) {
                        offset = Math.max(offset, update.updateId() + 1);
                    }
                    try {
                        updateService.handle(update);
                    } catch (RuntimeException ex) {
                        log.warn("Echec du traitement de l'update Telegram {} : {}",
                                update.updateId(), ex.getMessage());
                    }
                }
            } catch (TelegramApiException ex) {
                if (!running) {
                    break;
                }
                log.warn("Erreur polling Telegram : {}", ex.getMessage());
                sleepQuietly(backoff);
            } catch (RuntimeException ex) {
                if (!running) {
                    break;
                }
                log.warn("Erreur inattendue du polling Telegram : {}", ex.getMessage());
                sleepQuietly(backoff);
            }
        }
        log.info("Polling Telegram arrete");
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void stop() {
        running = false;
        Thread thread = worker;
        if (thread != null) {
            thread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE;
    }
}
