package com.example.Ecom_Backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CheckoutItemRequest(
        @NotNull(message = "productId is required")
        @Positive(message = "productId must be positive")
        Integer productId,

        @NotNull(message = "quantity is required")
        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 10000, message = "quantity must not exceed 10000")
        Integer quantity
) {
}
