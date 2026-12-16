package com.example.Ecom_Backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayMigrationsApplyCleanly() {
        Integer appliedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND version IN ('1', '2', '3')",
                Integer.class
        );
        assertThat(appliedCount).isEqualTo(3);
    }

    @Test
    void getApiGreetingReturnsOk() throws Exception {
        mockMvc.perform(get("/api"))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello Varma"));
    }

    @Test
    void listProductsReturnsSeededCatalog() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(8))))
                .andExpect(jsonPath("$[*].name", hasItem("iPhone 16 Pro")))
                .andExpect(jsonPath("$[*].name", hasItem("LEGO Technic Super Car")));
    }

    @Test
    void getProductByIdReturnsProductWhenFoundAnd404WhenMissing() throws Exception {
        mockMvc.perform(get("/api/product/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("iPhone 16 Pro"))
                .andExpect(jsonPath("$.category").value("Mobile"));

        mockMvc.perform(get("/api/product/99999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchProductsMatchesKeywordAcrossFields() throws Exception {
        mockMvc.perform(get("/api/products/search").param("keyword", "Apple"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[*].brand", hasItem("Apple")));

        mockMvc.perform(get("/api/products/search").param("keyword", "lego"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("LEGO Technic Super Car")));

        mockMvc.perform(get("/api/products/search").param("keyword", "no_such_product_xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void getProductImageReturnsPngWhenPresentAnd404WhenMissing() throws Exception {
        byte[] imageBytes = mockMvc.perform(get("/api/product/1/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertThat(imageBytes).hasSizeGreaterThan(8);
        assertThat(imageBytes[0]).isEqualTo((byte) 0x89);
        assertThat(imageBytes[1]).isEqualTo((byte) 0x50);
        assertThat(imageBytes[2]).isEqualTo((byte) 0x4E);
        assertThat(imageBytes[3]).isEqualTo((byte) 0x47);

        mockMvc.perform(get("/api/product/99999/image"))
                .andExpect(status().isNotFound());
    }
}
