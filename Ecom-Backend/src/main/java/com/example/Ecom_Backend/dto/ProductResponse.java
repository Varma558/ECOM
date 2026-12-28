package com.example.Ecom_Backend.dto;

import com.example.Ecom_Backend.model.Product;

import java.math.BigDecimal;
import java.util.Date;

public record ProductResponse(
        Integer id,
        String name,
        String description,
        String brand,
        BigDecimal price,
        String category,
        Date releaseDate,
        Boolean productAvailable,
        Integer stockQuantity,
        String imageName,
        String imageType
) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getBrand(),
                product.getPrice(),
                product.getCategory(),
                product.getReleaseDate(),
                product.getProductAvailable(),
                product.getStockQuantity(),
                product.getImageName(),
                product.getImageType()
        );
    }
}
