package com.example.Ecom_Backend;

import com.example.Ecom_Backend.model.Product;
import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(KeycloakTestJwtConfig.class)
class ResourceServerJwtIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepo productRepo;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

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

    @AfterEach
    void cleanup() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private MockMultipartFile productPart(String name) {
        String json = "{"
                + "\"name\":\"" + name + "\","
                + "\"description\":\"Resource server test product\","
                + "\"brand\":\"TestBrand\","
                + "\"price\":149.00,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-01-15\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":5"
                + "}";
        return new MockMultipartFile("product", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile imagePart() {
        return new MockMultipartFile("imageFile", "test.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG);
    }

    private Product createTrackedProduct(String name, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setDescription("Tracked resource server product");
        p.setBrand("TestBrand");
        p.setPrice(new BigDecimal("100.00"));
        p.setCategory("Electronics");
        p.setProductAvailable(stock > 0);
        p.setStockQuantity(stock);
        p.setImageName("rs.png");
        p.setImageType("image/png");
        p.setImageData(VALID_PNG);
        Product saved = productRepo.save(p);
        createdProductIds.add(saved.getId());
        return saved;
    }

    @Test
    void validAdminTokenCanCreateUpdateAndDeleteProducts() throws Exception {
        String adminToken = KeycloakTestTokens.adminToken();

        MvcResult created = mockMvc.perform(multipart("/api/product")
                        .file(productPart("Keycloak Created Product"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();

        Integer id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(id);

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/" + id)
                        .file(productPart("Keycloak Updated Product"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/product/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        createdProductIds.remove(id);
    }

    @Test
    void userTokenGets403OnWritesAndCanCheckout() throws Exception {
        String userToken = KeycloakTestTokens.userToken("kc-buyer@example.com");
        Product p = createTrackedProduct("User Checkout Item", 4);

        mockMvc.perform(multipart("/api/product")
                        .file(productPart("Forbidden User Create"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/" + p.getId())
                        .file(productPart("Forbidden User Update"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/product/" + p.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"productId\":" + p.getId() + ",\"quantity\":1}]"))
                .andExpect(status().isOk());
    }

    @Test
    void missingTokenGets401OnCheckoutAndWrites() throws Exception {
        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"productId\":1,\"quantity\":1}]"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(multipart("/api/product")
                        .file(productPart("Guest Product"))
                        .file(imagePart()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/1")
                        .file(productPart("Guest Update"))
                        .file(imagePart()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/product/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredWrongIssuerAndWrongKeyTokensAllGet401() throws Exception {
        String expired = KeycloakTestTokens.expiredToken("sub-exp", "exp@example.com", List.of("ADMIN"));
        String wrongIssuer = KeycloakTestTokens.wrongIssuerToken("sub-iss", "iss@example.com", List.of("ADMIN"));
        String wrongKey = KeycloakTestTokens.signedWithOtherKey("sub-key", "key@example.com", List.of("ADMIN"));

        for (String badToken : List.of(expired, wrongIssuer, wrongKey)) {
            mockMvc.perform(post("/api/checkout")
                            .header("Authorization", "Bearer " + badToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("[{\"productId\":1,\"quantity\":1}]"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));

            mockMvc.perform(multipart("/api/product")
                            .file(productPart("Rejected Write"))
                            .file(imagePart())
                            .header("Authorization", "Bearer " + badToken))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void tokenWithNoRolesOrMissingRealmAccessGets403OnWritesNot500() throws Exception {
        String emptyRolesToken = KeycloakTestTokens.tokenWithRoles("sub-empty", "empty@example.com", List.of());
        String missingRealmAccessToken = KeycloakTestTokens.tokenWithoutRealmAccess("sub-no-ra", "nora@example.com");

        mockMvc.perform(multipart("/api/product")
                        .file(productPart("No Roles Write"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + emptyRolesToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(multipart("/api/product")
                        .file(productPart("Missing RealmAccess Write"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + missingRealmAccessToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void realmAccessRolesMapExactKnownRolesAndIgnoreUnknownRoles() throws Exception {
        String nearMatchToken = KeycloakTestTokens.tokenWithRoles(
                "sub-exact",
                "exact@example.com",
                List.of("admin", "ROLE_ADMIN", "SUPER_ADMIN", "default-roles-ecom", "USER")
        );

        mockMvc.perform(multipart("/api/product")
                        .file(productPart("Case Sensitive Check"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + nearMatchToken))
                .andExpect(status().isForbidden());

        Jwt userJwt = jwtDecoder.decode(nearMatchToken);
        List<String> userAuthorities = jwtAuthenticationConverter.convert(userJwt).getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> !"FACTOR_BEARER".equals(authority))
                .toList();
        assertThat(userAuthorities).containsExactly("ROLE_USER");

        Jwt adminJwt = jwtDecoder.decode(KeycloakTestTokens.adminToken());
        List<String> adminAuthorities = jwtAuthenticationConverter.convert(adminJwt).getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> !"FACTOR_BEARER".equals(authority))
                .toList();
        assertThat(adminAuthorities).containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_USER");
    }
}
