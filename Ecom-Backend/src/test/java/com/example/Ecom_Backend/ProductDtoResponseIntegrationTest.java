package com.example.Ecom_Backend;

import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(SqlStatementCapture.class)
class ProductDtoResponseIntegrationTest extends AbstractIntegrationTest {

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

    @BeforeEach
    void resetSqlCapture() {
        SqlStatementCapture.clear();
    }

    @AfterEach
    void cleanupCreatedProducts() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private void assertNoImageColumnSelectedInSql() {
        List<String> selects = SqlStatementCapture.statements().stream()
                .map(sql -> sql.toLowerCase(Locale.ROOT))
                .filter(sql -> sql.contains("from product"))
                .toList();
        assertThat(selects).isNotEmpty();
        assertThat(selects).allSatisfy(sql ->
                assertThat(sql).doesNotContain("image_data")
        );
    }

    @Test
    void listProductsOmitsImageDataAndDoesNotSelectImageColumn() throws Exception {
        SqlStatementCapture.clear();

        MvcResult result = mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(8))))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].name").isNotEmpty())
                .andExpect(jsonPath("$[0].imageName").isNotEmpty())
                .andExpect(jsonPath("$[0].imageType").isNotEmpty())
                .andExpect(jsonPath("$[0].imageData").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("\"imageData\"");
        assertNoImageColumnSelectedInSql();
    }

    @Test
    void searchProductsOmitsImageDataAndDoesNotSelectImageColumn() throws Exception {
        SqlStatementCapture.clear();

        MvcResult result = mockMvc.perform(get("/api/products/search").param("keyword", "Apple"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[0].imageName").isNotEmpty())
                .andExpect(jsonPath("$[0].imageData").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("\"imageData\"");
        assertNoImageColumnSelectedInSql();
    }

    @Test
    void getProductByIdOmitsImageDataAndDoesNotSelectImageColumn() throws Exception {
        SqlStatementCapture.clear();

        MvcResult result = mockMvc.perform(get("/api/product/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("iPhone 16 Pro"))
                .andExpect(jsonPath("$.imageName").value("product_1.png"))
                .andExpect(jsonPath("$.imageType").value("image/png"))
                .andExpect(jsonPath("$.imageData").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("\"imageData\"");
        assertNoImageColumnSelectedInSql();

        mockMvc.perform(get("/api/product/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void postAndPutDoNotEchoImageBytesAndPutAcceptsProductResponsePayload() throws Exception {
        String adminToken = KeycloakTestTokens.adminToken();
        String createJson = "{"
                + "\"name\":\"DTO Upload Product\","
                + "\"description\":\"Uploaded without echoing bytes\","
                + "\"brand\":\"TestBrand\","
                + "\"price\":249.50,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-02-01\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":8"
                + "}";

        MockMultipartFile createPart = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE, createJson.getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile imagePart = new MockMultipartFile(
                "imageFile", "upload.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG
        );

        MvcResult createResult = mockMvc.perform(multipart("/api/product")
                        .file(createPart)
                        .file(imagePart)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("DTO Upload Product"))
                .andExpect(jsonPath("$.imageName").value("upload.png"))
                .andExpect(jsonPath("$.imageType").value("image/png"))
                .andExpect(jsonPath("$.imageData").doesNotExist())
                .andReturn();

        String createBody = createResult.getResponse().getContentAsString();
        assertThat(createBody).doesNotContain("\"imageData\"");
        Integer createdId = JsonPath.read(createBody, "$.id");
        createdProductIds.add(createdId);

        // Fetch ProductResponse (no imageData) and feed it directly into PUT /api/product/{id}
        MvcResult getResult = mockMvc.perform(get("/api/product/" + createdId))
                .andExpect(status().isOk())
                .andReturn();
        String dtoJson = getResult.getResponse().getContentAsString()
                .replace("\"DTO Upload Product\"", "\"DTO Updated Product\"");

        MockMultipartFile updatePart = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE, dtoJson.getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile updatedImagePart = new MockMultipartFile(
                "imageFile", "updated.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG
        );

        MvcResult putResult = mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/" + createdId)
                        .file(updatePart)
                        .file(updatedImagePart)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(putResult.getResponse().getContentAsString()).doesNotContain("\"imageData\"");

        mockMvc.perform(get("/api/product/" + createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("DTO Updated Product"));

        mockMvc.perform(get("/api/product/" + createdId + "/image"))
                .andExpect(status().isOk())
                .andExpect(status().is(200));
    }

    @Test
    void productResponseShapeMatchesSampleProductContractWithoutImageData() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/product/1"))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Object> body = JsonPath.read(result.getResponse().getContentAsString(), "$");
        assertThat(body.keySet()).containsExactlyInAnyOrderElementsOf(Set.of(
                "id",
                "name",
                "description",
                "brand",
                "price",
                "category",
                "releaseDate",
                "productAvailable",
                "stockQuantity",
                "imageName",
                "imageType"
        ));
        assertThat(body).doesNotContainKey("imageData");
        assertThat(body.get("id")).isInstanceOf(Number.class);
        assertThat(body.get("name")).isInstanceOf(String.class);
        assertThat(body.get("description")).isInstanceOf(String.class);
        assertThat(body.get("brand")).isInstanceOf(String.class);
        assertThat(body.get("price")).isInstanceOf(Number.class);
        assertThat(body.get("category")).isInstanceOf(String.class);
        assertThat(body.get("releaseDate")).isInstanceOf(String.class);
        assertThat(body.get("productAvailable")).isInstanceOf(Boolean.class);
        assertThat(body.get("stockQuantity")).isInstanceOf(Number.class);
        assertThat(body.get("imageName")).isInstanceOf(String.class);
        assertThat(body.get("imageType")).isInstanceOf(String.class);

        byte[] imageBytes = mockMvc.perform(get("/api/product/1/image"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(imageBytes).isNotEmpty();
    }

    @Test
    void deleteProductChecksExistenceWithoutLoadingImageColumn() throws Exception {
        String adminToken = KeycloakTestTokens.adminToken();
        String createJson = "{"
                + "\"name\":\"Delete Existence Check\","
                + "\"description\":\"Temp product for delete SQL check\","
                + "\"brand\":\"TestBrand\","
                + "\"price\":19.99,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-02-01\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":3"
                + "}";

        MockMultipartFile createPart = new MockMultipartFile(
                "product", "", MediaType.APPLICATION_JSON_VALUE, createJson.getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile imagePart = new MockMultipartFile(
                "imageFile", "del.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG
        );

        MvcResult createResult = mockMvc.perform(multipart("/api/product")
                        .file(createPart)
                        .file(imagePart)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();

        Integer createdId = JsonPath.read(createResult.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(createdId);

        SqlStatementCapture.clear();

        mockMvc.perform(delete("/api/product/" + createdId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string("Deleted"));

        assertNoImageColumnSelectedInSql();
        createdProductIds.remove(createdId);

        SqlStatementCapture.clear();

        mockMvc.perform(delete("/api/product/99999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Product not found"));

        assertNoImageColumnSelectedInSql();
    }
}
