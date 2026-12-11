package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.NotNull;

public record ConversationRequestDTO(
        @NotNull(message = "Le client est obligatoire")
        Long customerId
) {}
