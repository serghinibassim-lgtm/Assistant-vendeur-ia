package com.bassim.assistantvendeuria.telegram;

import com.bassim.assistantvendeuria.telegram.dto.TelegramUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/api/telegram")
public class TelegramWebhookController {

    public static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";

    private static final Logger log = LoggerFactory.getLogger(TelegramWebhookController.class);

    private final TelegramUpdateService updateService;
    private final TelegramProperties properties;

    public TelegramWebhookController(TelegramUpdateService updateService,
                                     TelegramProperties properties) {
        this.updateService = updateService;
        this.properties = properties;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> receive(@RequestHeader(value = SECRET_HEADER, required = false) String secret,
                                        @RequestBody(required = false) TelegramUpdate update) {
        if (!isValidSecret(secret)) {
            log.warn("Webhook Telegram refuse : secret invalide ou non configure");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (update == null) {
            return ResponseEntity.badRequest().build();
        }

        try {
            updateService.handle(update);
        } catch (TelegramApiException ex) {
            // L'update est journalise : repondre 200 evite que Telegram ne le rejoue
            // indefiniment lorsque seule l'envoi de la reponse a echoue.
            log.warn("Update Telegram {} traite sans reponse envoyee : {}",
                    update.updateId(), ex.getMessage());
        }
        return ResponseEntity.ok().build();
    }

    private boolean isValidSecret(String providedSecret) {
        String expectedSecret = properties.getWebhook().getSecret();
        if (!StringUtils.hasText(expectedSecret) || !StringUtils.hasText(providedSecret)) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        );
    }
}
