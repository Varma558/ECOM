package com.example.Ecom_Backend;

import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MultipartLimitIntegrationTest extends AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ProductRepo productRepo;

    private final List<Integer> createdProductIds = new ArrayList<>();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    private static final byte[] PNG_HEADER = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
    };

    @AfterEach
    void cleanup() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private String loginAsAdmin() throws Exception {
        String body = "{\"email\":\"" + TEST_ADMIN_EMAIL + "\",\"password\":\"" + TEST_ADMIN_PASSWORD + "\"}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return JsonPath.read(response.body(), "$.token");
    }

    private HttpResponse<String> uploadProduct(String token, byte[] imageBytes) throws Exception {
        String boundary = "----EcomBoundary" + UUID.randomUUID();
        String productJson = "{"
                + "\"name\":\"Multipart Test Product\","
                + "\"description\":\"Multipart limit test\","
                + "\"brand\":\"TestBrand\","
                + "\"price\":199.00,"
                + "\"category\":\"Electronics\","
                + "\"releaseDate\":\"2025-01-15\","
                + "\"productAvailable\":true,"
                + "\"stockQuantity\":5"
                + "}";

        byte[] multipartBody = buildMultipartBody(boundary, productJson, imageBytes);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/product"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(multipartBody))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private byte[] buildMultipartBody(String boundary, String productJson, byte[] imageBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write("Content-Disposition: form-data; name=\"product\"\r\n".getBytes(StandardCharsets.UTF_8));
        out.write("Content-Type: application/json\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(productJson.getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));

        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write("Content-Disposition: form-data; name=\"imageFile\"; filename=\"test.png\"\r\n".getBytes(StandardCharsets.UTF_8));
        out.write("Content-Type: image/png\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(imageBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    @Test
    void tomcatAllows3MbImageAndRejectsOver5MbWith4xxJson() throws Exception {
        String adminToken = loginAsAdmin();
        long countBefore = productRepo.count();

        byte[] valid3Mb = new byte[3 * 1024 * 1024];
        System.arraycopy(PNG_HEADER, 0, valid3Mb, 0, PNG_HEADER.length);
        HttpResponse<String> okResponse = uploadProduct(adminToken, valid3Mb);
        assertThat(okResponse.statusCode()).isEqualTo(201);
        Integer createdId = JsonPath.read(okResponse.body(), "$.id");
        createdProductIds.add(createdId);

        long countAfter3Mb = productRepo.count();
        assertThat(countAfter3Mb).isEqualTo(countBefore + 1);

        byte[] over5Mb = new byte[(5 * 1024 * 1024) + 1024];
        System.arraycopy(PNG_HEADER, 0, over5Mb, 0, PNG_HEADER.length);
        HttpResponse<String> tooLargeResponse = uploadProduct(adminToken, over5Mb);

        assertThat(tooLargeResponse.statusCode()).isBetween(400, 499);
        assertThat(tooLargeResponse.headers().firstValue("Content-Type").orElse(""))
                .contains("application/json");
        String message = JsonPath.read(tooLargeResponse.body(), "$.message");
        assertThat(message).isNotBlank();
        assertThat(productRepo.count()).isEqualTo(countAfter3Mb);
    }
}
