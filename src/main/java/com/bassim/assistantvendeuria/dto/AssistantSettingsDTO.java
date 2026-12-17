package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantSettingsDTO(
        boolean enabled,

        @NotBlank(message = "Le prompt systeme est obligatoire")
        @Size(max = 8000, message = "Le prompt systeme est limite a 8000 caracteres")
        String systemPrompt,

        @NotBlank(message = "Le message de secours est obligatoire")
        @Size(max = 1000, message = "Le message de secours est limite a 1000 caracteres")
        String fallbackMessage,

        @Min(value = 1, message = "L'historique doit contenir au moins 1 message")
        @Max(value = 100, message = "L'historique est limite a 100 messages")
        int historyLimit,

        @Min(value = 1, message = "La recherche doit retourner au moins 1 produit")
        @Max(value = 50, message = "La recherche est limitee a 50 produits")
        int maxSearchResults,

        @Min(value = 1, message = "Le brouillon doit etre valide au moins 1 minute")
        @Max(value = 1440, message = "Le brouillon est limite a 1440 minutes")
        int pendingOrderTtlMinutes
) {
}
