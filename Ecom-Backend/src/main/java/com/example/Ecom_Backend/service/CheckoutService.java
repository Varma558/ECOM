package com.example.Ecom_Backend.service;

import com.example.Ecom_Backend.dto.CheckoutItemRequest;
import com.example.Ecom_Backend.dto.CheckoutLineResponse;
import com.example.Ecom_Backend.dto.CheckoutResponse;
import com.example.Ecom_Backend.exception.InsufficientStockException;
import com.example.Ecom_Backend.exception.ResourceNotFoundException;
import com.example.Ecom_Backend.repo.ProductRepo;
import com.example.Ecom_Backend.repo.ProductRepo.ProductCheckoutInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CheckoutService {

    private final ProductRepo productRepo;

    public CheckoutService(ProductRepo productRepo) {
        this.productRepo = productRepo;
    }

    @Transactional
    public CheckoutResponse checkout(List<CheckoutItemRequest> items) {
        // TreeMap combines duplicate productIds and keeps keys sorted in ascending productId order
        // so concurrent transactions always update rows in the same order (preventing AB-BA deadlocks).
        Map<Integer, Integer> quantitiesByProductId = new TreeMap<>();
        for (CheckoutItemRequest item : items) {
            quantitiesByProductId.merge(item.productId(), item.quantity(), Math::addExact);
        }

        Map<Integer, ProductCheckoutInfo> productsById = productRepo.findCheckoutInfoByIds(quantitiesByProductId.keySet())
                .stream()
                .collect(Collectors.toMap(ProductCheckoutInfo::getId, Function.identity()));

        List<CheckoutLineResponse> lines = new ArrayList<>(quantitiesByProductId.size());
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (Map.Entry<Integer, Integer> entry : quantitiesByProductId.entrySet()) {
            Integer productId = entry.getKey();
            int qty = entry.getValue();

            ProductCheckoutInfo info = productsById.get(productId);
            if (info == null) {
                throw new ResourceNotFoundException("Product not found: " + productId);
            }
            if (!Boolean.TRUE.equals(info.getProductAvailable())) {
                throw new InsufficientStockException("Product is unavailable: " + info.getName());
            }
            if (info.getStockQuantity() == null || info.getStockQuantity() < qty) {
                throw new InsufficientStockException("Insufficient stock for product: " + info.getName());
            }

            int updated = productRepo.decrementStockIfAvailable(productId, qty);
            if (updated == 0) {
                throw new InsufficientStockException("Insufficient stock for product: " + info.getName());
            }

            BigDecimal lineTotal = info.getPrice().multiply(BigDecimal.valueOf(qty));
            totalAmount = totalAmount.add(lineTotal);
            lines.add(new CheckoutLineResponse(productId, info.getName(), qty, info.getPrice(), lineTotal));
        }

        return new CheckoutResponse(totalAmount, lines);
    }
}
