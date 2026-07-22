package com.medha.serviceregistrydemo.orderservice.dto;

import java.math.BigDecimal;

/**
 * Mirrors the subset of product-service's ProductResponse fields that order-service needs.
 * Deserialized from the Feign call made through {@code client.ProductClient}.
 */
public record ProductDto(
        Long id,
        String name,
        String sku,
        BigDecimal price,
        Integer stockQuantity
) {
}
