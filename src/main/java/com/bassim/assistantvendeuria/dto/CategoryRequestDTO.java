package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.NotBlank;

public record CategoryRequestDTO(
        @NotBlank(message = "Le nom est obligatoire")
        String name,
        String description
) {}