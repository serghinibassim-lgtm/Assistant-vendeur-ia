package com.bassim.assistantvendeuria.dto;

import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.SenderType;

import java.time.LocalDateTime;

public record MessageResponseDTO(
        Long id,
        Long conversationId,
        SenderType senderType,
        MessageType messageType,
        String content,
        String sentById,
        String sentByName,
        Long telegramMessageId,
        LocalDateTime createdAt
) {}
