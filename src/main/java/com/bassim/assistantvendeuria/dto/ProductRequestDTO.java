package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ProductRequestDTO(
        @NotBlank(message = "Le SKU est obligatoire")
        String sku,
        @NotBlank(message = "Le nom est obligatoire")
        String name,
        String description,
        @NotNull @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit etre positif")
        BigDecimal price,
        Long categoryId,
        boolean active
) {}