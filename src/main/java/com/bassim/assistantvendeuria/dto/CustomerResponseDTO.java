package com.bassim.assistantvendeuria.dto;

public record CustomerResponseDTO(
        Long id,
        String fullName,
        String telegramChatId,
        String telegramUsername,
        String phoneNumber
) {}
