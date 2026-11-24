package com.bassim.assistantvendeuria.dto;

import com.bassim.assistantvendeuria.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponseDTO(Long id, String orderNumber, Long customerId, OrderStatus status, BigDecimal total, LocalDateTime createdAt, List<OrderItemResponseDTO> items) {}