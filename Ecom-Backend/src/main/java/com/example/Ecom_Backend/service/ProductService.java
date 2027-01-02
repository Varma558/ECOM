package com.example.Ecom_Backend.service;

import com.example.Ecom_Backend.dto.ProductResponse;
import com.example.Ecom_Backend.exception.InvalidImageException;
import com.example.Ecom_Backend.exception.ResourceNotFoundException;
import com.example.Ecom_Backend.model.Product;
import com.example.Ecom_Backend.repo.ProductRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ProductService {

    private static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    @Autowired
    private ProductRepo repo;

    public List<ProductResponse> getAllProducts(){
        return repo.findAllProductResponses();
    }

    public ProductResponse getProductById(int id) {
        return repo.findProductResponseById(id).orElse(null);
    }

    public Product getProductImage(int id) {
        return repo.findById(id).orElse(null);
    }

    public boolean existsById(int id) {
        return repo.existsById(id);
    }

    public ProductResponse addProduct(Product product, MultipartFile imageFile) throws IOException {
        product.setId(null);
        validateAndApplyImage(product, imageFile);
        return ProductResponse.from(repo.save(product));
    }

    public Product updateProduct(int id, Product product, MultipartFile imageFile) throws IOException {
        Product existing = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        validateAndApplyImage(existing, imageFile);
        existing.setName(product.getName());
        existing.setDescription(product.getDescription());
        existing.setBrand(product.getBrand());
        existing.setPrice(product.getPrice());
        existing.setCategory(product.getCategory());
        existing.setReleaseDate(product.getReleaseDate());
        existing.setProductAvailable(product.getProductAvailable());
        existing.setStockQuantity(product.getStockQuantity());
        return repo.save(existing);
    }

    @Transactional
    public void deleteProductById(int id) {
        repo.deleteProductByIdDirect(id);
    }

    public List<ProductResponse> searchProducts(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return repo.findAllProductResponses();
        }
        return repo.searchProductResponses(keyword.trim());
    }

    private void validateAndApplyImage(Product target, MultipartFile imageFile) throws IOException {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new InvalidImageException("Image file is required");
        }
        if (imageFile.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new InvalidImageException("Image size must not exceed 5 MB");
        }

        String normalizedType = normalizeContentType(imageFile.getContentType());
        if (!ALLOWED_IMAGE_TYPES.contains(normalizedType)) {
            throw new InvalidImageException("Only JPEG, PNG, and WebP images are allowed");
        }

        byte[] bytes = imageFile.getBytes();
        if (bytes.length > MAX_IMAGE_SIZE_BYTES) {
            throw new InvalidImageException("Image size must not exceed 5 MB");
        }
        if (!matchesMagicBytes(normalizedType, bytes)) {
            throw new InvalidImageException("Image file content does not match an allowed JPEG, PNG, or WebP format");
        }

        target.setImageName(imageFile.getOriginalFilename());
        target.setImageType(normalizedType);
        target.setImageData(bytes);
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semicolon = contentType.indexOf(';');
        String base = semicolon >= 0 ? contentType.substring(0, semicolon) : contentType;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    private boolean matchesMagicBytes(String contentType, byte[] bytes) {
        return switch (contentType) {
            case "image/png" -> isPng(bytes);
            case "image/jpeg" -> isJpeg(bytes);
            case "image/webp" -> isWebp(bytes);
            default -> false;
        };
    }

    private boolean isPng(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A;
    }

    private boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
    }

    private boolean isWebp(byte[] bytes) {
        return bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }
}
