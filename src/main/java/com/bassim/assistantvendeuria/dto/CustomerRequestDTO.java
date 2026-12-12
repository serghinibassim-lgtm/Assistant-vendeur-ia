package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerRequestDTO(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 255, message = "Le nom ne doit pas depasser 255 caracteres")
        String fullName,

        @Size(max = 64, message = "L'identifiant Telegram ne doit pas depasser 64 caracteres")
        String telegramChatId,

        @Size(max = 64, message = "Le pseudo Telegram ne doit pas depasser 64 caracteres")
        String telegramUsername,

        @Size(max = 32, message = "Le telephone ne doit pas depasser 32 caracteres")
        String phoneNumber
) {}
