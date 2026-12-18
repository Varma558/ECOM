package com.example.Ecom_Backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record CheckoutResponse(
        BigDecimal totalAmount,
        List<CheckoutLineResponse> items
) {
}
