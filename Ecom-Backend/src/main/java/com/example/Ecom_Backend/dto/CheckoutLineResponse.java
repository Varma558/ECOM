package com.example.Ecom_Backend.dto;

import java.math.BigDecimal;

public record CheckoutLineResponse(
        Integer productId,
        String name,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {
}
