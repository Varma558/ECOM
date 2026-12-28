package com.example.Ecom_Backend;

import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import dasniko.testcontainers.keycloak.KeycloakContainer;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.utility.MountableFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class KeycloakRealIntegrationTest {

    private static final String REALM = "ecom";
    private static final String TEST_DIRECT_CLIENT_ID = "ecom-test-direct";
    private static final String ADMIN_USERNAME = "kc-integration-admin";
    private static final String ADMIN_SECRET = UUID.randomUUID().toString();
    private static final String USER_EMAIL = "real-user@example.com";
    private static final String USER_SECRET = UUID.randomUUID() + "Aa1!";
    private static final String ADMIN_EMAIL = "real-admin@example.com";
    private static final String ADMIN_USER_SECRET = UUID.randomUUID() + "Aa1!";

    static final KeycloakContainer KEYCLOAK_CONTAINER = new KeycloakContainer("quay.io/keycloak/keycloak:26.8.4")
            .withAdminUsername(ADMIN_USERNAME)
            .withAdminPassword(ADMIN_SECRET)
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Path.of("keycloak", "ecom-realm.json").toAbsolutePath()),
                    "/opt/keycloak/data/import/ecom-realm.json"
            );

    static {
        AbstractIntegrationTest.MYSQL_CONTAINER.start();
        KEYCLOAK_CONTAINER.start();
    }

    @DynamicPropertySource
    static void registerRealKeycloakProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AbstractIntegrationTest.MYSQL_CONTAINER::getJdbcUrl);
        registry.add("spring.datasource.username", AbstractIntegrationTest.MYSQL_CONTAINER::getUsername);
        registry.add("spring.datasource.password", AbstractIntegrationTest.MYSQL_CONTAINER::getPassword);
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> KEYCLOAK_CONTAINER.getIssuerUrl(REALM));
        registry.add("app.cors.allowed-origin", () -> "http://localhost:5173");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    @BeforeAll
    static void provisionTestClientAndUsers() {
        try (Keycloak adminClient = KEYCLOAK_CONTAINER.getKeycloakAdminClient()) {
            RealmResource ecomRealm = adminClient.realm(REALM);

            ClientRepresentation testClient = new ClientRepresentation();
            testClient.setClientId(TEST_DIRECT_CLIENT_ID);
            testClient.setEnabled(true);
            testClient.setPublicClient(true);
            testClient.setProtocol("openid-connect");
            testClient.setDirectAccessGrantsEnabled(true);
            testClient.setStandardFlowEnabled(false);
            try (Response clientResp = ecomRealm.clients().create(testClient)) {
                assertThat(clientResp.getStatus()).isBetween(200, 299);
            }

            createRealmUser(ecomRealm, USER_EMAIL, "Real", "Buyer", USER_SECRET, List.of());
            createRealmUser(ecomRealm, ADMIN_EMAIL, "Real", "Admin", ADMIN_USER_SECRET, List.of("ADMIN"));
        }
    }

    private static void createRealmUser(
            RealmResource realm,
            String email,
            String firstName,
            String lastName,
            String password,
            List<String> extraRoleNames
    ) {
        UserRepresentation user = new UserRepresentation();
        user.setUsername(email);
        user.setEmail(email);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmailVerified(true);
        user.setEnabled(true);

        String userId;
        try (Response resp = realm.users().create(user)) {
            userId = CreatedResponseUtil.getCreatedId(resp);
        }

        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(password);
        credential.setTemporary(false);
        realm.users().get(userId).resetPassword(credential);

        if (!extraRoleNames.isEmpty()) {
            List<RoleRepresentation> rolesToAdd = extraRoleNames.stream()
                    .map(name -> realm.roles().get(name).toRepresentation())
                    .toList();
            realm.users().get(userId).roles().realmLevel().add(rolesToAdd);
        }
    }

    @BeforeEach
    void clearUsersTable() {
        jdbcTemplate.execute("DELETE FROM users");
    }

    @AfterEach
    void cleanupProducts() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private MockMultipartFile productPart(String name) {
        String json = "{"
                + "\"name\":\"" + name + "\","
                + "\"description\":\"Real Keycloak test product\","
                + "\"brand\":\"TestBrand\","
                + "\"price\":199.00,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-01-15\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":5"
                + "}";
        return new MockMultipartFile("product", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile imagePart() {
        return new MockMultipartFile("imageFile", "real.png", MediaType.IMAGE_PNG_VALUE, VALID_PNG);
    }

    @SuppressWarnings("unchecked")
    private List<String> extractRealmRoles(String token) {
        Jwt jwt = jwtDecoder.decode(token);
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        assertThat(realmAccess).isNotNull();
        Collection<String> roles = (Collection<String>) realmAccess.get("roles");
        assertThat(roles).isNotNull();
        return List.copyOf(roles);
    }

    @Test
    void realUserTokenHasDefaultUserRoleAndCreatesLocalRowViaMe() throws Exception {
        String userToken = KEYCLOAK_CONTAINER.getAccessToken(
                REALM,
                TEST_DIRECT_CLIENT_ID,
                USER_EMAIL,
                USER_SECRET
        );

        List<String> roles = extractRealmRoles(userToken);
        assertThat(roles).contains("USER").doesNotContain("ADMIN");

        MvcResult result = mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(USER_EMAIL))
                .andExpect(jsonPath("$.displayName").value("Real Buyer"))
                .andExpect(jsonPath("$.sub").isNotEmpty())
                .andExpect(jsonPath("$.role").doesNotExist())
                .andReturn();

        String sub = JsonPath.read(result.getResponse().getContentAsString(), "$.sub");
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE keycloak_id = ?",
                Integer.class,
                sub
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    void realAdminTokenCreatesProductAndRealUserTokenGets403() throws Exception {
        String userToken = KEYCLOAK_CONTAINER.getAccessToken(
                REALM,
                TEST_DIRECT_CLIENT_ID,
                USER_EMAIL,
                USER_SECRET
        );
        String adminToken = KEYCLOAK_CONTAINER.getAccessToken(
                REALM,
                TEST_DIRECT_CLIENT_ID,
                ADMIN_EMAIL,
                ADMIN_USER_SECRET
        );

        assertThat(extractRealmRoles(adminToken)).contains("ADMIN", "USER");

        mockMvc.perform(multipart("/api/product")
                        .file(productPart("Blocked User Product"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        MvcResult created = mockMvc.perform(multipart("/api/product")
                        .file(productPart("Real Keycloak Admin Product"))
                        .file(imagePart())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Real Keycloak Admin Product"))
                .andReturn();

        Integer id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        createdProductIds.add(id);
    }

    @Test
    void masterRealmTokenAndMissingTokenReturn401() throws Exception {
        String masterToken = KEYCLOAK_CONTAINER.getAccessToken(
                "master",
                "admin-cli",
                ADMIN_USERNAME,
                ADMIN_SECRET
        );

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"productId\":1,\"quantity\":1}]"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
