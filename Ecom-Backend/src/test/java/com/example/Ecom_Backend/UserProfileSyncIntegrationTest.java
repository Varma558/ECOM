package com.example.Ecom_Backend;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserProfileSyncIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Environment environment;

    @BeforeEach
    void clearUsersTable() {
        jdbcTemplate.execute("DELETE FROM users");
    }

    private void insertLegacyUserWithoutKeycloakId(String email) {
        Integer passwordHashColumnCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'password_hash'",
                Integer.class
        );
        if (passwordHashColumnCount != null && passwordHashColumnCount > 0) {
            jdbcTemplate.update(
                    "INSERT INTO users (email, password_hash, role) VALUES (?, ?, ?)",
                    email,
                    "$2a$10$legacyhash",
                    "USER"
            );
        } else {
            jdbcTemplate.update("INSERT INTO users (email) VALUES (?)", email);
        }
    }

    @Test
    void oldAuthEndpointsReturn404AndOldSecretPropsAreAbsent() throws Exception {
        String token = KeycloakTestTokens.userToken("probe-sub", "probe@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"password\":\"secret\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/auth/register")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"password\":\"secret\"}"))
                .andExpect(status().isNotFound());

        assertThat(environment.containsProperty("jwt.secret")).isFalse();
        assertThat(environment.containsProperty("app.admin.email")).isFalse();
        assertThat(environment.containsProperty("app.admin.password")).isFalse();
    }

    @Test
    void meReturns401ForGuests() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void firstAuthenticatedMeCreatesOneRowKeyedBySubAndDoesNotDuplicateOrStoreRoles() throws Exception {
        String token = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-alice",
                "alice@example.com",
                "Alice Buyer",
                true,
                List.of("ADMIN", "USER")
        );

        MvcResult first = mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.sub").value("kc-sub-alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.displayName").value("Alice Buyer"))
                .andExpect(jsonPath("$.keycloakId").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        Number firstId = JsonPath.read(first.getResponse().getContentAsString(), "$.id");

        MvcResult second = mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstId.longValue()))
                .andReturn();

        Number secondId = JsonPath.read(second.getResponse().getContentAsString(), "$.id");
        assertThat(secondId.longValue()).isEqualTo(firstId.longValue());

        List<String> columns = jdbcTemplate.queryForList(
                "SELECT COLUMN_NAME FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = 'users'",
                String.class
        );
        assertThat(columns).doesNotContain("role", "password_hash");

        Integer rowCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE keycloak_id = ?",
                Integer.class,
                "kc-sub-alice"
        );
        assertThat(rowCount).isEqualTo(1);
    }

    @Test
    void simultaneousFirstRequestsCreateExactlyOneRow() throws Exception {
        String token = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-concurrent",
                "concurrent@example.com",
                "Concurrent User",
                true,
                List.of("USER")
        );

        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MvcResult>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                Callable<MvcResult> task = () -> {
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    return mockMvc.perform(get("/api/me")
                                    .header("Authorization", "Bearer " + token))
                            .andReturn();
                };
                futures.add(executor.submit(task));
            }

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            Set<Long> returnedIds = new HashSet<>();
            for (Future<MvcResult> future : futures) {
                MvcResult res = future.get(30, TimeUnit.SECONDS);
                assertThat(res.getResponse().getStatus()).isEqualTo(200);
                Number id = JsonPath.read(res.getResponse().getContentAsString(), "$.id");
                returnedIds.add(id.longValue());
            }

            assertThat(returnedIds).hasSize(1);
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE keycloak_id = ?",
                    Integer.class,
                    "kc-sub-concurrent"
            );
            assertThat(count).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void changedEmailInTokenUpdatesLocalRow() throws Exception {
        String initialToken = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-rename",
                "before@example.com",
                "Before Name",
                true,
                List.of("USER")
        );
        MvcResult initial = mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + initialToken))
                .andExpect(status().isOk())
                .andReturn();
        Number id = JsonPath.read(initial.getResponse().getContentAsString(), "$.id");

        String updatedToken = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-rename",
                "after@example.com",
                "After Name",
                true,
                List.of("USER")
        );
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + updatedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.longValue()))
                .andExpect(jsonPath("$.email").value("after@example.com"))
                .andExpect(jsonPath("$.displayName").value("After Name"));

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT email, display_name FROM users WHERE id = ?",
                id.longValue()
        );
        assertThat(row.get("email")).isEqualTo("after@example.com");
        assertThat(row.get("display_name")).isEqualTo("After Name");
    }

    @Test
    void existingRowWithoutKeycloakIdLinksOnlyWhenEmailVerifiedIsTrue() throws Exception {
        insertLegacyUserWithoutKeycloakId("legacy-link@example.com");
        Long legacyId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?",
                Long.class,
                "legacy-link@example.com"
        );

        String unverifiedToken = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-unverified",
                "legacy-link@example.com",
                "Unverified Attacker",
                false,
                List.of("USER")
        );
        MvcResult unverifiedRes = mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + unverifiedToken))
                .andExpect(status().isOk())
                .andReturn();
        Number unverifiedId = JsonPath.read(unverifiedRes.getResponse().getContentAsString(), "$.id");
        assertThat(unverifiedId.longValue()).isNotEqualTo(legacyId);

        String legacyKeycloakIdAfterUnverified = jdbcTemplate.queryForObject(
                "SELECT keycloak_id FROM users WHERE id = ?",
                String.class,
                legacyId
        );
        assertThat(legacyKeycloakIdAfterUnverified).isNull();

        String verifiedToken = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-verified-owner",
                "legacy-link@example.com",
                "Verified Legacy Owner",
                true,
                List.of("USER")
        );
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + verifiedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(legacyId))
                .andExpect(jsonPath("$.sub").value("kc-sub-verified-owner"));

        String linkedKeycloakId = jdbcTemplate.queryForObject(
                "SELECT keycloak_id FROM users WHERE id = ?",
                String.class,
                legacyId
        );
        assertThat(linkedKeycloakId).isEqualTo("kc-sub-verified-owner");
    }

    @Test
    void tokenWithoutEmailClaimStillWorks() throws Exception {
        String noEmailToken = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-no-email",
                null,
                "No Email User",
                false,
                List.of("USER")
        );

        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + noEmailToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value("kc-sub-no-email"))
                .andExpect(jsonPath("$.displayName").value("No Email User"))
                .andExpect(jsonPath("$.email").isEmpty());

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT keycloak_id, email, display_name FROM users WHERE keycloak_id = ?",
                "kc-sub-no-email"
        );
        assertThat(row.get("keycloak_id")).isEqualTo("kc-sub-no-email");
        assertThat(row.get("email")).isNull();
        assertThat(row.get("display_name")).isEqualTo("No Email User");
    }

    @Test
    void emailBelongingToAnotherSubDoesNotReturn500AndKeepsStoredEmail() throws Exception {
        String ownerToken = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-owner",
                "shared@example.com",
                "Owner",
                true,
                List.of("USER")
        );
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());

        String challengerInitial = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-challenger",
                "challenger@example.com",
                "Challenger",
                true,
                List.of("USER")
        );
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + challengerInitial))
                .andExpect(status().isOk());

        String challengerConflict = KeycloakTestTokens.tokenWithClaims(
                "kc-sub-challenger",
                "shared@example.com",
                "Challenger",
                true,
                List.of("USER")
        );
        mockMvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + challengerConflict))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value("kc-sub-challenger"))
                .andExpect(jsonPath("$.email").value("challenger@example.com"));

        String ownerEmail = jdbcTemplate.queryForObject(
                "SELECT email FROM users WHERE keycloak_id = ?",
                String.class,
                "kc-sub-owner"
        );
        String challengerEmail = jdbcTemplate.queryForObject(
                "SELECT email FROM users WHERE keycloak_id = ?",
                String.class,
                "kc-sub-challenger"
        );
        assertThat(ownerEmail).isEqualTo("shared@example.com");
        assertThat(challengerEmail).isEqualTo("challenger@example.com");
    }
}
