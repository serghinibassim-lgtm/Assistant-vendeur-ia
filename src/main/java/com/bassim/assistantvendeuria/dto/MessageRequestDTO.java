package com.bassim.assistantvendeuria.dto;

import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.SenderType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MessageRequestDTO(
        @NotNull(message = "Le type d'expediteur est obligatoire")
        SenderType senderType,
        MessageType messageType,
        @NotBlank(message = "Le contenu du message est obligatoire")
        String content,
        Long telegramMessageId
) {}
