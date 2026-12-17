package com.bassim.assistantvendeuria.telegram;

import com.bassim.assistantvendeuria.services.HumanMessageCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelegramHumanMessageListenerTest {

    @Mock
    private TelegramBotClient botClient;

    private TelegramHumanMessageListener listener;

    @BeforeEach
    void setUp() {
        listener = new TelegramHumanMessageListener(botClient);
    }

    @Test
    void sendsHumanMessageToCustomerChat() {
        when(botClient.isConfigured()).thenReturn(true);

        listener.onHumanMessage(new HumanMessageCreatedEvent(10L, "555", "Je prends le relais"));

        verify(botClient).sendText("555", "Je prends le relais");
    }

    @Test
    void skipsSendingWhenTelegramNotConfigured() {
        when(botClient.isConfigured()).thenReturn(false);

        listener.onHumanMessage(new HumanMessageCreatedEvent(10L, "555", "Bonjour"));

        verify(botClient, never()).sendText("555", "Bonjour");
    }

    @Test
    void sendFailureDoesNotPropagate() {
        when(botClient.isConfigured()).thenReturn(true);
        doThrow(new TelegramApiException("HTTP 400"))
                .when(botClient).sendText("555", "Bonjour");

        assertThatCode(() -> listener.onHumanMessage(new HumanMessageCreatedEvent(10L, "555", "Bonjour")))
                .doesNotThrowAnyException();
    }
}
