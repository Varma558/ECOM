package com.example.Ecom_Backend;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

public abstract class AbstractIntegrationTest {

    protected static final String TEST_JWT_SECRET =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    protected static final String TEST_ADMIN_EMAIL = "admin@ecom.local";
    protected static final String TEST_ADMIN_PASSWORD = "AdminPassword123!";

    @ServiceConnection
    static final MySQLContainer MYSQL_CONTAINER = new MySQLContainer("mysql:8.0")
            .withDatabaseName("Ecom")
            .withUsername("test")
            .withPassword("test");

    static {
        MYSQL_CONTAINER.start();
    }

    @DynamicPropertySource
    static void registerTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL_CONTAINER::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL_CONTAINER::getUsername);
        registry.add("spring.datasource.password", MYSQL_CONTAINER::getPassword);
        registry.add("jwt.secret", () -> TEST_JWT_SECRET);
        registry.add("jwt.expiration-seconds", () -> "3600");
        registry.add("app.admin.email", () -> TEST_ADMIN_EMAIL);
        registry.add("app.admin.password", () -> TEST_ADMIN_PASSWORD);
        registry.add("app.cors.allowed-origin", () -> "http://localhost:5173");
    }
}
