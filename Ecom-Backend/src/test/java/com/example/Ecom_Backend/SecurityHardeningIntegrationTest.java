package com.example.Ecom_Backend;

import com.example.Ecom_Backend.model.Product;
import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityHardeningIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepo productRepo;

    private final List<Integer> createdProductIds = new ArrayList<>();

    // Minimal valid 1x1 PNG
    private static final byte[] VALID_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x02, 0x00, 0x00, 0x00, (byte) 0x90, 0x77, 0x53,
            (byte) 0xDE, 0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41,
            0x54, 0x08, (byte) 0xD7, 0x63, (byte) 0xF8, (byte) 0xCF, (byte) 0xC0, 0x00,
            0x00, 0x00, 0x03, 0x00, 0x01, 0x00, 0x18, (byte) 0xDD,
            (byte) 0x8D, (byte) 0xB0, 0x00, 0x00, 0x00, 0x00, 0x49, 0x45,
            0x4E, 0x44, (byte) 0xAE, 0x42, 0x60, (byte) 0x82
    };

    // Minimal JPEG header bytes (SOI + APP0)
    private static final byte[] VALID_JPEG = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
    };

    // Minimal RIFF....WEBP header bytes
    private static final byte[] VALID_WEBP = new byte[]{
            0x52, 0x49, 0x46, 0x46,
            0x24, 0x00, 0x00, 0x00,
            0x57, 0x45, 0x42, 0x50,
            0x56, 0x50, 0x38, 0x20
    };

    @AfterEach
    void cleanupCreatedProducts() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private String loginAs(String email, String password) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private String registerOrLoginUser(String email, String password) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        if (result.getResponse().getStatus() == 201) {
            return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
        }
        return loginAs(email, password);
    }

    private MockMultipartFile productPart(String json) {
        return new MockMultipartFile(
                "product",
                "",
                MediaType.APPLICATION_JSON_VALUE,
                json.getBytes(StandardCharsets.UTF_8)
        );
    }

    private MockMultipartFile imagePart(String filename, String contentType, byte[] bytes) {
        return new MockMultipartFile("imageFile", filename, contentType, bytes);
    }

    private String validProductJson(Integer id, String name) {
        String idField = id == null ? "" : "\"id\":" + id + ",";
        return "{"
                + idField
                + "\"name\":\"" + name + "\","
                + "\"description\":\"Test product description\","
                + "\"brand\":\"TestBrand\","
                + "\"price\":99.99,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-01-15\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":10"
                + "}";
    }

    private Product createTrackedProduct(String name) {
        Product p = new Product();
        p.setName(name);
        p.setDescription("Initial description");
        p.setBrand("InitialBrand");
        p.setPrice(new BigDecimal("49.99"));
        p.setCategory("Electronics");
        p.setProductAvailable(true);
        p.setStockQuantity(5);
        p.setImageName("init.png");
        p.setImageType("image/png");
        p.setImageData(VALID_PNG);
        Product saved = productRepo.save(p);
        createdProductIds.add(saved.getId());
        return saved;
    }

    @Test
    void productWritesWithoutTokenReturn401JsonAndDoNotChangeDatabase() throws Exception {
        long countBefore = productRepo.count();
        String originalName = productRepo.findById(1).orElseThrow().getName();

        mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Guest Product")))
                        .file(imagePart("test.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/1")
                        .file(productPart(validProductJson(1, "Hacked Name")))
                        .file(imagePart("test.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(delete("/api/product/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));

        assertThat(productRepo.count()).isEqualTo(countBefore);
        assertThat(productRepo.findById(1).orElseThrow().getName()).isEqualTo(originalName);
    }

    @Test
    void productWritesAsStandardUserReturn403JsonAndDoNotChangeDatabase() throws Exception {
        String userToken = registerOrLoginUser("phase3user@example.com", "Password123!");
        long countBefore = productRepo.count();
        String originalName = productRepo.findById(1).orElseThrow().getName();

        mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "User Product")))
                        .file(imagePart("test.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/1")
                        .file(productPart(validProductJson(1, "User Updated Name")))
                        .file(imagePart("test.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/product/1")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));

        assertThat(productRepo.count()).isEqualTo(countBefore);
        assertThat(productRepo.findById(1).orElseThrow().getName()).isEqualTo(originalName);
    }

    @Test
    void productWritesAsAdminSucceedForPngJpegAndWebp() throws Exception {
        String adminToken = loginAs(TEST_ADMIN_EMAIL, TEST_ADMIN_PASSWORD);

        MvcResult pngResult = mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Admin PNG Product")))
                        .file(imagePart("p.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Admin PNG Product"))
                .andReturn();
        Integer pngId = JsonPath.read(pngResult.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(pngId);

        MvcResult jpegResult = mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Admin JPEG Product")))
                        .file(imagePart("p.jpg", MediaType.IMAGE_JPEG_VALUE, VALID_JPEG))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        Integer jpegId = JsonPath.read(jpegResult.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(jpegId);

        MvcResult webpResult = mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Admin WebP Product")))
                        .file(imagePart("p.webp", "image/webp", VALID_WEBP))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        Integer webpId = JsonPath.read(webpResult.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(webpId);

        mockMvc.perform(delete("/api/product/" + pngId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        createdProductIds.remove(pngId);
        assertThat(productRepo.findById(pngId)).isEmpty();
    }

    @Test
    void updateProductUsesPathIdOverBodyIdAndReturns404ForMissingWithoutCreating() throws Exception {
        String adminToken = loginAs(TEST_ADMIN_EMAIL, TEST_ADMIN_PASSWORD);
        Product target = createTrackedProduct("Target Product");
        Product other = createTrackedProduct("Other Product");
        long countBefore = productRepo.count();

        // Body has other.getId(), but path id (target.getId()) must win
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/" + target.getId())
                        .file(productPart(validProductJson(other.getId(), "Updated Via Path")))
                        .file(imagePart("updated.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        assertThat(productRepo.count()).isEqualTo(countBefore);
        assertThat(productRepo.findById(target.getId()).orElseThrow().getName()).isEqualTo("Updated Via Path");
        assertThat(productRepo.findById(other.getId()).orElseThrow().getName()).isEqualTo("Other Product");

        // Missing path id must return 404 and not create a new row or overwrite body id
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/999999")
                        .file(productPart(validProductJson(other.getId(), "Should Not Create")))
                        .file(imagePart("missing.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        assertThat(productRepo.count()).isEqualTo(countBefore);
        assertThat(productRepo.findById(other.getId()).orElseThrow().getName()).isEqualTo("Other Product");
        assertThat(productRepo.findById(999999)).isEmpty();
    }

    @Test
    void corsAllowsOnlyConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/products")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(get("/api/products")
                        .header("Origin", "https://evil.example.com"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void invalidSpoofedAndOversizedImagesAreRejectedWithoutChangingDatabase() throws Exception {
        String adminToken = loginAs(TEST_ADMIN_EMAIL, TEST_ADMIN_PASSWORD);
        long countBefore = productRepo.count();

        // Unsupported media type
        mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Bad Type")))
                        .file(imagePart("notes.txt", MediaType.TEXT_PLAIN_VALUE, "hello".getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Spoofed PNG header (declared image/png, content is plain text)
        mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Spoofed Image")))
                        .file(imagePart("fake.png", MediaType.IMAGE_PNG_VALUE, "not-a-real-png".getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Oversized (> 5 MB)
        byte[] over5Mb = new byte[(5 * 1024 * 1024) + 1];
        System.arraycopy(VALID_PNG, 0, over5Mb, 0, VALID_PNG.length);
        mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, "Huge Image")))
                        .file(imagePart("huge.png", MediaType.IMAGE_PNG_VALUE, over5Mb))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        assertThat(productRepo.count()).isEqualTo(countBefore);
    }

    @Test
    void errorsDoNotLeakRawExceptionMessages() throws Exception {
        String adminToken = loginAs(TEST_ADMIN_EMAIL, TEST_ADMIN_PASSWORD);
        long countBefore = productRepo.count();

        // Exceeds VARCHAR(255) on product.name to trigger DB error if unhandled
        String overlongName = "A".repeat(300);
        mockMvc.perform(multipart("/api/product")
                        .file(productPart(validProductJson(null, overlongName)))
                        .file(imagePart("ok.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().is4xxClientError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(not(containsString("Data truncation"))))
                .andExpect(content().string(not(containsString("could not execute statement"))))
                .andExpect(content().string(not(containsString("SQL"))))
                .andExpect(content().string(not(containsString("Exception"))));

        // Malformed product JSON part
        mockMvc.perform(multipart("/api/product")
                        .file(productPart("{not-valid-json"))
                        .file(imagePart("ok.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(not(containsString("Jackson"))))
                .andExpect(content().string(not(containsString("Exception"))));

        assertThat(productRepo.count()).isEqualTo(countBefore);
    }
}
