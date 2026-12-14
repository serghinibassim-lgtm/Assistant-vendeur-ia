package com.bassim.assistantvendeuria.ai;

import com.bassim.assistantvendeuria.dto.ConversationResponseDTO;
import com.bassim.assistantvendeuria.dto.MessageRequestDTO;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.MessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.env.MockEnvironment;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiControllerTest {

    @Mock
    private AiService aiService;

    @Mock
    private ConversationService conversationService;

    @Mock
    private MessageService messageService;

    private AiController controller;

    @BeforeEach
    void setUp() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.ai.model.chat", "openai")
                .withProperty("spring.ai.openai.chat.model", "llama-3.1-8b-instant");
        controller = new AiController(aiService, conversationService, messageService, environment);
    }

    @Test
    void replyStoresCustomerMessageAndAiAnswer() {
        ConversationResponseDTO conversation = new ConversationResponseDTO(
                6L, 19L, "Local", ConversationStatus.AI_ACTIVE,
                null, null, LocalDateTime.now(), LocalDateTime.now());
        when(conversationService.findById(6L)).thenReturn(conversation);
        when(aiService.reply(6L, 19L)).thenReturn(Optional.of("Bonjour, voici nos smartphones."));

        ResponseEntity<?> response = controller.reply(
                new AiController.AiReplyRequest(6L, "  Je cherche un smartphone.  "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .isEqualTo(new AiController.AiReplyResponse(6L, "Bonjour, voici nos smartphones."));

        ArgumentCaptor<MessageRequestDTO> captor = ArgumentCaptor.forClass(MessageRequestDTO.class);
        verify(messageService, times(2)).add(eq(6L), captor.capture(), isNull());
        List<MessageRequestDTO> saved = captor.getAllValues();
        assertThat(saved.get(0).senderType()).isEqualTo(SenderType.CUSTOMER);
        assertThat(saved.get(0).messageType()).isEqualTo(MessageType.TEXT);
        assertThat(saved.get(0).content()).isEqualTo("Je cherche un smartphone.");
        assertThat(saved.get(1).senderType()).isEqualTo(SenderType.AI);
        assertThat(saved.get(1).content()).isEqualTo("Bonjour, voici nos smartphones.");
    }

    @Test
    void replyDoesNotStoreAiMessageWhenModelIsUnavailable() {
        ConversationResponseDTO conversation = new ConversationResponseDTO(
                6L, 19L, "Local", ConversationStatus.AI_ACTIVE,
                null, null, LocalDateTime.now(), LocalDateTime.now());
        when(conversationService.findById(6L)).thenReturn(conversation);
        when(aiService.reply(6L, 19L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = controller.reply(
                new AiController.AiReplyRequest(6L, "Je cherche un smartphone."));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        ArgumentCaptor<MessageRequestDTO> captor = ArgumentCaptor.forClass(MessageRequestDTO.class);
        verify(messageService).add(eq(6L), captor.capture(), isNull());
        assertThat(captor.getValue().senderType()).isEqualTo(SenderType.CUSTOMER);
    }
}
