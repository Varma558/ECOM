package com.example.Ecom_Backend;

import com.example.Ecom_Backend.model.Product;
import com.example.Ecom_Backend.repo.ProductRepo;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CheckoutIntegrationTest extends AbstractIntegrationTest {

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

    @AfterEach
    void cleanupCreatedProducts() {
        for (Integer id : createdProductIds) {
            productRepo.deleteById(id);
        }
        createdProductIds.clear();
    }

    private Product createProduct(String name, String price, int stockQuantity) {
        Product p = new Product();
        p.setName(name);
        p.setDescription("Checkout test product");
        p.setBrand("TestBrand");
        p.setPrice(new BigDecimal(price));
        p.setCategory("Electronics");
        p.setProductAvailable(stockQuantity > 0);
        p.setStockQuantity(stockQuantity);
        p.setImageName("checkout.png");
        p.setImageType("image/png");
        p.setImageData(VALID_PNG);
        Product saved = productRepo.save(p);
        createdProductIds.add(saved.getId());
        return saved;
    }

    private String registerOrLoginUser(String email, String password) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        if (reg.getResponse().getStatus() == 201) {
            return JsonPath.read(reg.getResponse().getContentAsString(), "$.token");
        }
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(login.getResponse().getContentAsString(), "$.token");
    }

    @Test
    void guestCheckoutReturns401JsonAndDoesNotChangeStock() throws Exception {
        Product p = createProduct("Guest Guarded Item", "100.00", 5);

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"productId\":" + p.getId() + ",\"quantity\":1}]"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));

        Product reloaded = productRepo.findById(p.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isEqualTo(5);
        assertThat(reloaded.getProductAvailable()).isTrue();
    }

    @Test
    void userCheckoutReducesStockSetsUnavailableAtZeroAndIgnoresClientPrices() throws Exception {
        String userToken = registerOrLoginUser("buyer1@example.com", "Password123!");
        Product p1 = createProduct("Server Priced Laptop", "1000.00", 5);
        Product p2 = createProduct("Last Two Headsets", "50.00", 2);

        String payload = "["
                + "{\"productId\":" + p1.getId() + ",\"quantity\":2,\"price\":0.01},"
                + "{\"productId\":" + p2.getId() + ",\"quantity\":2,\"price\":0.01}"
                + "]";

        MvcResult result = mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        Number totalAmount = JsonPath.read(result.getResponse().getContentAsString(), "$.totalAmount");
        assertThat(new BigDecimal(totalAmount.toString())).isEqualByComparingTo("2100.00");

        Product updated1 = productRepo.findById(p1.getId()).orElseThrow();
        assertThat(updated1.getStockQuantity()).isEqualTo(3);
        assertThat(updated1.getProductAvailable()).isTrue();

        Product updated2 = productRepo.findById(p2.getId()).orElseThrow();
        assertThat(updated2.getStockQuantity()).isEqualTo(0);
        assertThat(updated2.getProductAvailable()).isFalse();
    }

    @Test
    void emptyItemListGets400AndDoesNotChangeStock() throws Exception {
        String userToken = registerOrLoginUser("buyer2@example.com", "Password123!");
        Product p = createProduct("Untouched Empty Cart Item", "25.00", 4);

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        assertThat(productRepo.findById(p.getId()).orElseThrow().getStockQuantity()).isEqualTo(4);
    }

    @Test
    void unknownProductIdGets404AndChangesNothing() throws Exception {
        String userToken = registerOrLoginUser("buyer3@example.com", "Password123!");
        Product p = createProduct("Existing Before Missing", "40.00", 4);

        String payload = "["
                + "{\"productId\":" + p.getId() + ",\"quantity\":1},"
                + "{\"productId\":999999,\"quantity\":1}"
                + "]";

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        Product reloaded = productRepo.findById(p.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isEqualTo(4);
        assertThat(reloaded.getProductAvailable()).isTrue();
    }

    @Test
    void invalidZeroNegativeAndHugeQuantitiesGet400AndDoNotChangeStock() throws Exception {
        String userToken = registerOrLoginUser("buyer4@example.com", "Password123!");
        Product p = createProduct("Quantity Guard Item", "30.00", 5);

        for (String badQty : List.of("0", "-2", "100000", "999999999999")) {
            mockMvc.perform(post("/api/checkout")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("[{\"productId\":" + p.getId() + ",\"quantity\":" + badQty + "}]"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
        }

        Product reloaded = productRepo.findById(p.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isEqualTo(5);
        assertThat(reloaded.getProductAvailable()).isTrue();
    }

    @Test
    void insufficientStockReturns409NamingItemAndRollsBackAllItems() throws Exception {
        String userToken = registerOrLoginUser("buyer5@example.com", "Password123!");
        Product sufficient = createProduct("Alpha Keyboard", "80.00", 5);
        Product insufficient = createProduct("Beta Monitor", "300.00", 2);

        String payload = "["
                + "{\"productId\":" + sufficient.getId() + ",\"quantity\":2},"
                + "{\"productId\":" + insufficient.getId() + ",\"quantity\":3}"
                + "]";

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value(containsString("Beta Monitor")));

        Product reloadedSufficient = productRepo.findById(sufficient.getId()).orElseThrow();
        Product reloadedInsufficient = productRepo.findById(insufficient.getId()).orElseThrow();
        assertThat(reloadedSufficient.getStockQuantity()).isEqualTo(5);
        assertThat(reloadedSufficient.getProductAvailable()).isTrue();
        assertThat(reloadedInsufficient.getStockQuantity()).isEqualTo(2);
        assertThat(reloadedInsufficient.getProductAvailable()).isTrue();
    }

    @Test
    void duplicateProductIdInSameCheckoutChecksCombinedQuantityAgainstStock() throws Exception {
        String userToken = registerOrLoginUser("buyer6@example.com", "Password123!");
        Product p = createProduct("Combined Stock Item", "60.00", 3);

        // Combined quantity = 2 + 2 = 4 > 3 -> must fail with 409 and leave stock at 3
        String overStockPayload = "["
                + "{\"productId\":" + p.getId() + ",\"quantity\":2},"
                + "{\"productId\":" + p.getId() + ",\"quantity\":2}"
                + "]";

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overStockPayload))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value(containsString("Combined Stock Item")));

        Product afterRejected = productRepo.findById(p.getId()).orElseThrow();
        assertThat(afterRejected.getStockQuantity()).isEqualTo(3);
        assertThat(afterRejected.getProductAvailable()).isTrue();

        // Combined quantity = 1 + 2 = 3 == stock -> must succeed and set stock to 0
        String exactStockPayload = "["
                + "{\"productId\":" + p.getId() + ",\"quantity\":1},"
                + "{\"productId\":" + p.getId() + ",\"quantity\":2}"
                + "]";

        mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exactStockPayload))
                .andExpect(status().isOk());

        Product afterSuccess = productRepo.findById(p.getId()).orElseThrow();
        assertThat(afterSuccess.getStockQuantity()).isEqualTo(0);
        assertThat(afterSuccess.getProductAvailable()).isFalse();
    }

    @Test
    void tenConcurrentCheckoutsOfLastItemAllowOnlyOneToSucceedAndKeepStockAtZero() throws Exception {
        String userToken = registerOrLoginUser("buyer7@example.com", "Password123!");
        Product lastItem = createProduct("Limited Edition Watch", "500.00", 1);
        String payload = "[{\"productId\":" + lastItem.getId() + ",\"quantity\":1}]";

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threadCount; i++) {
                Callable<Integer> task = () -> {
                    readyLatch.countDown();
                    startLatch.await(10, TimeUnit.SECONDS);
                    MvcResult res = mockMvc.perform(post("/api/checkout")
                                    .header("Authorization", "Bearer " + userToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andReturn();
                    return res.getResponse().getStatus();
                };
                futures.add(executor.submit(task));
            }

            assertThat(readyLatch.await(10, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            int successCount = 0;
            int conflictCount = 0;
            for (Future<Integer> future : futures) {
                int status = future.get(30, TimeUnit.SECONDS);
                if (status == 200) {
                    successCount++;
                } else if (status == 409) {
                    conflictCount++;
                } else {
                    throw new AssertionError("Unexpected HTTP status during concurrent checkout: " + status);
                }
            }

            assertThat(successCount).isEqualTo(1);
            assertThat(conflictCount).isEqualTo(9);

            Product reloaded = productRepo.findById(lastItem.getId()).orElseThrow();
            assertThat(reloaded.getStockQuantity()).isEqualTo(0);
            assertThat(reloaded.getProductAvailable()).isFalse();
        } finally {
            executor.shutdownNow();
        }
    }
}
