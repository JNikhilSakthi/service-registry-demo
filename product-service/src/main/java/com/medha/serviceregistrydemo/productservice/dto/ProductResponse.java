package com.medha.serviceregistrydemo.productservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Outbound representation of a product. This is also the shape order-service's Feign
 * client deserializes, since it consumes this same GET /api/products/{id} endpoint.
 */
public record ProductResponse(
        Long id,
        String name,
        String description,
        String sku,
        BigDecimal price,
        Integer stockQuantity,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
