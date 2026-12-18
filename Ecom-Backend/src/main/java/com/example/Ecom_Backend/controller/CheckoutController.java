package com.example.Ecom_Backend.controller;

import com.example.Ecom_Backend.dto.CheckoutItemRequest;
import com.example.Ecom_Backend.dto.CheckoutResponse;
import com.example.Ecom_Backend.service.CheckoutService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<CheckoutResponse> checkout(
            @RequestBody
            @NotEmpty(message = "Checkout items must not be empty")
            @Size(max = 50, message = "Checkout cannot exceed 50 line items")
            List<@NotNull @Valid CheckoutItemRequest> items
    ) {
        return ResponseEntity.ok(checkoutService.checkout(items));
    }
}
