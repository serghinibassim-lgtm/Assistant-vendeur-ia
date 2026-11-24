package com.bassim.assistantvendeuria.dto;

import com.bassim.assistantvendeuria.enums.MovementType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockMovementRequestDTO(
        @NotNull MovementType type,
        @NotNull @Min(1) Integer quantity,
        String reason
) {}