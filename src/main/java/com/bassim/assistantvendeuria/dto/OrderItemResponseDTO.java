package com.bassim.assistantvendeuria.dto;

import java.math.BigDecimal;

public record OrderItemResponseDTO(Long id, Long productId, String productName, Integer quantity, BigDecimal unitPrice, BigDecimal subtotal) {}