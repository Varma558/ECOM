package com.example.Ecom_Backend.repo;

import com.example.Ecom_Backend.dto.ProductResponse;
import com.example.Ecom_Backend.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepo extends JpaRepository<Product, Integer> {

    interface ProductCheckoutInfo {
        Integer getId();

        String getName();

        BigDecimal getPrice();

        Boolean getProductAvailable();

        Integer getStockQuantity();
    }

    @Query("""
            SELECT new com.example.Ecom_Backend.dto.ProductResponse(
                p.id,
                p.name,
                p.description,
                p.brand,
                p.price,
                p.category,
                p.releaseDate,
                p.productAvailable,
                p.stockQuantity,
                p.imageName,
                p.imageType
            )
            FROM Product p
            """)
    List<ProductResponse> findAllProductResponses();

    @Query("""
            SELECT new com.example.Ecom_Backend.dto.ProductResponse(
                p.id,
                p.name,
                p.description,
                p.brand,
                p.price,
                p.category,
                p.releaseDate,
                p.productAvailable,
                p.stockQuantity,
                p.imageName,
                p.imageType
            )
            FROM Product p
            WHERE p.id = :id
            """)
    Optional<ProductResponse> findProductResponseById(@Param("id") int id);

    @Query("""
            SELECT new com.example.Ecom_Backend.dto.ProductResponse(
                p.id,
                p.name,
                p.description,
                p.brand,
                p.price,
                p.category,
                p.releaseDate,
                p.productAvailable,
                p.stockQuantity,
                p.imageName,
                p.imageType
            )
            FROM Product p
            WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.category) LIKE LOWER(CONCAT('%', :keyword, '%'))
            """)
    List<ProductResponse> searchProductResponses(@Param("keyword") String keyword);

    @Query("""
            SELECT p.id AS id,
                   p.name AS name,
                   p.price AS price,
                   p.productAvailable AS productAvailable,
                   p.stockQuantity AS stockQuantity
            FROM Product p
            WHERE p.id IN :ids
            ORDER BY p.id ASC
            """)
    List<ProductCheckoutInfo> findCheckoutInfoByIds(@Param("ids") Collection<Integer> ids);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.productAvailable = CASE WHEN (p.stockQuantity - :qty) > 0 THEN true ELSE false END,
                p.stockQuantity = p.stockQuantity - :qty
            WHERE p.id = :id
              AND p.productAvailable = true
              AND p.stockQuantity >= :qty
            """)
    int decrementStockIfAvailable(@Param("id") Integer id, @Param("qty") int qty);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Product p WHERE p.id = :id")
    void deleteProductByIdDirect(@Param("id") int id);
}
