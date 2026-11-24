package com.bassim.assistantvendeuria.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OrderRequestDTO(
        @NotNull Long customerId,
        @NotEmpty List<OrderItemRequestDTO> items
) {}