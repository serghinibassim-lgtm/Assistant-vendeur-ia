package com.bassim.assistantvendeuria.telegram;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelegramWebhookRegistrarTest {

    @Mock
    private TelegramBotClient botClient;

    private TelegramProperties properties;
    private TelegramWebhookRegistrar registrar;

    @BeforeEach
    void setUp() {
        properties = new TelegramProperties();
        registrar = new TelegramWebhookRegistrar(botClient, properties);
    }

    @Test
    void doesNothingWhenAutoRegisterIsDisabled() {
        registrar.run(null);

        verifyNoInteractions(botClient);
    }

    @Test
    void registersWebhookWhenConfigurationIsComplete() {
        properties.getWebhook().setAutoRegister(true);
        properties.getWebhook().setUrl("https://example.com/api/telegram/webhook");
        properties.getWebhook().setSecret("secret");
        when(botClient.isConfigured()).thenReturn(true);

        registrar.run(null);

        verify(botClient).setWebhook("https://example.com/api/telegram/webhook", "secret");
    }

    @Test
    void skipsRegistrationWhenBotTokenIsMissing() {
        properties.getWebhook().setAutoRegister(true);
        properties.getWebhook().setUrl("https://example.com/api/telegram/webhook");
        properties.getWebhook().setSecret("secret");
        when(botClient.isConfigured()).thenReturn(false);

        registrar.run(null);

        verify(botClient, never()).setWebhook(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }
}
