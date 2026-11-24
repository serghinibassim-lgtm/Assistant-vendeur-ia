package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.NotBlank;

public record CustomerRequestDTO(
        @NotBlank(message = "Le nom est obligatoire")
        String fullName,
        @NotBlank(message = "Le numero WhatsApp est obligatoire")
        String whatsappNumber
) {}