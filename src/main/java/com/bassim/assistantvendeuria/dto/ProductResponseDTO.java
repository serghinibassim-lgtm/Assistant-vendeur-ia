package com.bassim.assistantvendeuria.dto;

import java.math.BigDecimal;

public record ProductResponseDTO(Long id, String sku, String name, String description, BigDecimal price, boolean active, Long categoryId, String categoryName) {}