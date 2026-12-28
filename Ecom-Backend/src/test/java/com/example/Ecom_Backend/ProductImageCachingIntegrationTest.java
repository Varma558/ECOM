package com.example.Ecom_Backend;

import com.example.Ecom_Backend.model.Product;
import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProductImageCachingIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepo productRepo;

    private final List<Integer> createdProductIds = new ArrayList<>();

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

    private static final byte[] VALID_JPEG = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
    };

    @AfterEach
    void cleanupCreatedProducts() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private static void assertStrongQuotedEtagAndNoCache(MvcResult result) {
        String cacheControl = String.join(", ", result.getResponse().getHeaders(HttpHeaders.CACHE_CONTROL))
                .toLowerCase(Locale.ROOT);
        assertThat(cacheControl).contains("no-cache");
        assertThat(cacheControl).doesNotContain("no-store");

        String etag = result.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(etag).isNotBlank();
        assertThat(etag).startsWith("\"").endsWith("\"");
        assertThat(etag).doesNotStartWith("W/");
        assertThat(etag.length()).isGreaterThan(2);
    }

    @Test
    void imageResponseIsPublicWithNoCacheHeaderNoStoreAbsentAndStrongQuotedEtag() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/product/1/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty();
        assertStrongQuotedEtagAndNoCache(result);

        MvcResult nonImageResult = mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andReturn();
        String nonImageCacheControl = String.join(", ", nonImageResult.getResponse().getHeaders(HttpHeaders.CACHE_CONTROL))
                .toLowerCase(Locale.ROOT);
        assertThat(nonImageCacheControl).contains("no-store");
    }

    @Test
    void conditionalIfNoneMatchHandlesMatchListWildcardMismatchAndMissing() throws Exception {
        MvcResult baseline = mockMvc.perform(get("/api/product/1/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn();

        byte[] expectedBytes = baseline.getResponse().getContentAsByteArray();
        assertStrongQuotedEtagAndNoCache(baseline);
        String etag = baseline.getResponse().getHeader(HttpHeaders.ETAG);

        // Exact matching If-None-Match -> 304, empty body, same ETag
        MvcResult exactMatch = mockMvc.perform(get("/api/product/1/image")
                        .header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified())
                .andReturn();
        assertThat(exactMatch.getResponse().getContentAsByteArray()).isEmpty();
        assertThat(exactMatch.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo(etag);
        assertStrongQuotedEtagAndNoCache(exactMatch);

        // List of multiple ETags containing match -> 304, empty body, same ETag
        MvcResult listMatch = mockMvc.perform(get("/api/product/1/image")
                        .header(HttpHeaders.IF_NONE_MATCH, "\"other-1\", " + etag + ", \"other-2\""))
                .andExpect(status().isNotModified())
                .andReturn();
        assertThat(listMatch.getResponse().getContentAsByteArray()).isEmpty();
        assertThat(listMatch.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo(etag);

        // Weak validator W/<etag> -> 304, empty body, same strong ETag
        MvcResult weakMatch = mockMvc.perform(get("/api/product/1/image")
                        .header(HttpHeaders.IF_NONE_MATCH, "W/" + etag))
                .andExpect(status().isNotModified())
                .andReturn();
        assertThat(weakMatch.getResponse().getContentAsByteArray()).isEmpty();
        assertThat(weakMatch.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo(etag);

        // Wildcard * -> 304, empty body, same ETag
        MvcResult wildcardMatch = mockMvc.perform(get("/api/product/1/image")
                        .header(HttpHeaders.IF_NONE_MATCH, "*"))
                .andExpect(status().isNotModified())
                .andReturn();
        assertThat(wildcardMatch.getResponse().getContentAsByteArray()).isEmpty();
        assertThat(wildcardMatch.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo(etag);

        // Non-matching If-None-Match -> 200 with image bytes and same ETag
        MvcResult mismatch = mockMvc.perform(get("/api/product/1/image")
                        .header(HttpHeaders.IF_NONE_MATCH, "\"non-matching-etag\""))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn();
        assertThat(mismatch.getResponse().getContentAsByteArray()).isEqualTo(expectedBytes);
        assertThat(mismatch.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo(etag);
    }

    @Test
    void updatingProductImageChangesEtagReturnsNewBytesAndInvalidatesOldEtag() throws Exception {
        String adminToken = KeycloakTestTokens.adminToken();
        String productJson = "{"
                + "\"name\":\"Cache Update Test Product\","
                + "\"description\":\"Tests ETag invalidation on image update\","
                + "\"brand\":\"CacheBrand\","
                + "\"price\":99.00,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-03-01\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":5"
                + "}";

        MockMultipartFile createPart = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE, productJson.getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile initialImage = new MockMultipartFile(
                "imageFile", "initial.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG
        );

        MvcResult created = mockMvc.perform(multipart("/api/product")
                        .file(createPart)
                        .file(initialImage)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();

        Integer id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(id);

        MvcResult initialFetch = mockMvc.perform(get("/api/product/" + id + "/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn();
        assertStrongQuotedEtagAndNoCache(initialFetch);
        String oldEtag = initialFetch.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(initialFetch.getResponse().getContentAsByteArray()).isEqualTo(VALID_PNG);

        // Update product image to JPEG bytes
        MockMultipartFile updatePart = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE, productJson.getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile updatedImage = new MockMultipartFile(
                "imageFile", "updated.jpg", MediaType.IMAGE_JPEG_VALUE, VALID_JPEG
        );

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/" + id)
                        .file(updatePart)
                        .file(updatedImage)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        MvcResult updatedFetch = mockMvc.perform(get("/api/product/" + id + "/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn();
        assertStrongQuotedEtagAndNoCache(updatedFetch);
        String newEtag = updatedFetch.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(newEtag).isNotEqualTo(oldEtag);
        assertThat(updatedFetch.getResponse().getContentAsByteArray()).isEqualTo(VALID_JPEG);

        // Old ETag must NOT return 304; must return 200 with new bytes and new ETag
        MvcResult staleEtagRequest = mockMvc.perform(get("/api/product/" + id + "/image")
                        .header(HttpHeaders.IF_NONE_MATCH, oldEtag))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn();
        assertThat(staleEtagRequest.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo(newEtag);
        assertThat(staleEtagRequest.getResponse().getContentAsByteArray()).isEqualTo(VALID_JPEG);

        // New ETag returns 304
        MvcResult freshEtagRequest = mockMvc.perform(get("/api/product/" + id + "/image")
                        .header(HttpHeaders.IF_NONE_MATCH, newEtag))
                .andExpect(status().isNotModified())
                .andReturn();
        assertThat(freshEtagRequest.getResponse().getContentAsByteArray()).isEmpty();
    }

    @Test
    void missingProductOrProductWithoutImageReturns404EvenWithIfNoneMatch() throws Exception {
        mockMvc.perform(get("/api/product/99999/image"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/product/99999/image")
                        .header(HttpHeaders.IF_NONE_MATCH, "*"))
                .andExpect(status().isNotFound());

        Product productWithoutImage = new Product();
        productWithoutImage.setName("No Image Product");
        productWithoutImage.setDescription("Product stored without image bytes");
        productWithoutImage.setBrand("TestBrand");
        productWithoutImage.setPrice(BigDecimal.valueOf(10.00));
        productWithoutImage.setCategory("Electronics");
        productWithoutImage.setReleaseDate(new Date());
        productWithoutImage.setProductAvailable(true);
        productWithoutImage.setStockQuantity(1);
        productWithoutImage.setImageData(null);
        Product saved = productRepo.save(productWithoutImage);
        createdProductIds.add(saved.getId());

        mockMvc.perform(get("/api/product/" + saved.getId() + "/image"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/product/" + saved.getId() + "/image")
                        .header(HttpHeaders.IF_NONE_MATCH, "*"))
                .andExpect(status().isNotFound());
    }
}
