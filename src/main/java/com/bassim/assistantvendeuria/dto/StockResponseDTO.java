package com.bassim.assistantvendeuria.dto;

public record StockResponseDTO(Long id, Long productId, String productName, Integer quantity, Integer minimumQuantity) {}