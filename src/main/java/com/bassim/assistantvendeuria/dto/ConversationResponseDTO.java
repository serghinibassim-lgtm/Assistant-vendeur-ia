package com.bassim.assistantvendeuria.dto;

import com.bassim.assistantvendeuria.enums.ConversationStatus;

import java.time.LocalDateTime;

public record ConversationResponseDTO(
        Long id,
        Long customerId,
        String customerName,
        ConversationStatus status,
        String assignedAgentId,
        String assignedAgentName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
