package com.example.Ecom_Backend;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MigrationV5IntegrationTest {

    @Test
    void v5MigratesExistingV4UsersPreservingRowsWithNullKeycloakId() {
        try (MySQLContainer mysql = new MySQLContainer("mysql:8.0")
                .withDatabaseName("Ecom")
                .withUsername("test")
                .withPassword("test")) {
            mysql.start();

            DriverManagerDataSource dataSource = new DriverManagerDataSource(
                    mysql.getJdbcUrl(),
                    mysql.getUsername(),
                    mysql.getPassword()
            );
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);

            Flyway flywayToV4 = Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration")
                    .target("4")
                    .load();
            flywayToV4.migrate();

            jdbc.update(
                    "INSERT INTO users (email, password_hash, role) VALUES (?, ?, ?)",
                    "legacy.user@example.com",
                    "$2a$10$legacyuserhash",
                    "USER"
            );
            jdbc.update(
                    "INSERT INTO users (email, password_hash, role) VALUES (?, ?, ?)",
                    "legacy.admin@example.com",
                    "$2a$10$legacyadminhash",
                    "ADMIN"
            );

            Flyway flywayToLatest = Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration")
                    .load();
            MigrateResult v5Result = flywayToLatest.migrate();

            assertThat(v5Result.migrationsExecuted).isGreaterThanOrEqualTo(1);
            Integer v5SuccessCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '5' AND success = 1",
                    Integer.class
            );
            assertThat(v5SuccessCount).isEqualTo(1);

            List<String> columns = jdbc.queryForList(
                    "SELECT COLUMN_NAME FROM information_schema.columns "
                            + "WHERE table_schema = DATABASE() AND table_name = 'users'",
                    String.class
            );
            assertThat(columns)
                    .contains("keycloak_id", "display_name", "email")
                    .doesNotContain("password_hash", "role");

            String keycloakIdNullable = jdbc.queryForObject(
                    "SELECT IS_NULLABLE FROM information_schema.columns "
                            + "WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'keycloak_id'",
                    String.class
            );
            assertThat(keycloakIdNullable).isEqualToIgnoringCase("YES");

            Integer keycloakIdUniqueIndexCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.statistics "
                            + "WHERE table_schema = DATABASE() AND table_name = 'users' "
                            + "AND column_name = 'keycloak_id' AND non_unique = 0",
                    Integer.class
            );
            assertThat(keycloakIdUniqueIndexCount).isGreaterThanOrEqualTo(1);

            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT email, keycloak_id FROM users ORDER BY id"
            );
            assertThat(rows).hasSize(2);
            assertThat(rows.get(0).get("email")).isEqualTo("legacy.user@example.com");
            assertThat(rows.get(0).get("keycloak_id")).isNull();
            assertThat(rows.get(1).get("email")).isEqualTo("legacy.admin@example.com");
            assertThat(rows.get(1).get("keycloak_id")).isNull();
        }
    }
}
