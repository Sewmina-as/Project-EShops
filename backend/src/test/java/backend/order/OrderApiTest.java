package backend.order;

import backend.config.DevDataSeeder;
import backend.service.OrderService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end HTTP tests of cart and checkout: totals, stock reservation, idempotency, ownership,
 * cancellation, admin fulfilment and automatic expiry. Each test uses its own user and product so
 * tests cannot disturb each other.
 */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class OrderApiTest {

    private static final String PASSWORD = "Str0ngPassw0rd!";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private OrderService orderService;

    // ------------------------------------------------------------------ helpers

    private String newCustomer() throws Exception {
        String email = "buyer-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"fullName\":\"Buyer\"}"))
                .andExpect(status().isCreated());
        return login(email, PASSWORD);
    }

    private String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + JsonPath.<String>read(r.getResponse().getContentAsString(), "$.accessToken");
    }

    private String admin() throws Exception {
        return login(DevDataSeeder.ADMIN_EMAIL, DevDataSeeder.DEV_PASSWORD);
    }

    /** Creates a product through the admin API and returns its id. */
    private long newProduct(String adminToken, String price, int stock) throws Exception {
        String body = """
                {"name":"Order test %s","description":"d","brand":"B","price":%s,"categoryId":1,
                 "imageUrl":"https://picsum.photos/seed/o/400/400","stock":%d}
                """.formatted(UUID.randomUUID(), price, stock);
        MvcResult r = mvc.perform(post("/api/v1/admin/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private int stockOf(String adminToken, long productId) throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/admin/products/" + productId).header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.stock");
    }

    private void addToCart(String token, long productId, int quantity) throws Exception {
        mvc.perform(post("/api/v1/cart/items").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + productId + ",\"quantity\":" + quantity + "}"))
                .andExpect(status().isOk());
    }

    private static String orderBody(String paymentMethod, String note) {
        return """
                {"shippingAddress":{"fullName":"Test Buyer","phone":"+94 77 123 4567","line1":"12 Galle Road",
                 "city":"Colombo","country":"LK"},"paymentMethod":"%s","note":"%s"}
                """.formatted(paymentMethod, note);
    }

    private MvcResult placeOrder(String token, String key, String paymentMethod) throws Exception {
        return mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content(orderBody(paymentMethod, "note"))).andReturn();
    }

    private static String orderId(MvcResult r) throws Exception {
        return JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    }

    private static String key() {
        return "key-" + UUID.randomUUID();
    }

    // ------------------------------------------------------------------ cart

    @Test
    void cartAndOrderEndpointsRequireLogin() throws Exception {
        mvc.perform(get("/api/v1/cart")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/orders").header("Idempotency-Key", key())).andExpect(status().isUnauthorized());
    }

    @Test
    void cartLifecycleAndTotals() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "1000.00", 10);

        addToCart(token, p, 2);
        addToCart(token, p, 1); // merges into the same line

        mvc.perform(get("/api/v1/cart").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.itemCount").value(3))
                .andExpect(jsonPath("$.subtotal").value(3000.00))
                .andExpect(jsonPath("$.shippingFee").value(350.00))
                .andExpect(jsonPath("$.total").value(3350.00))
                .andExpect(jsonPath("$.currency").value("LKR"))
                .andExpect(jsonPath("$.hasIssues").value(false))
                .andExpect(header().string("Cache-Control", containsString("no-store")));

        mvc.perform(put("/api/v1/cart/items/" + p).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(5));

        mvc.perform(delete("/api/v1/cart/items/" + p).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.shippingFee").value(0.00));
    }

    @Test
    void cartRejectsInvalidChanges() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "100.00", 3);

        mvc.perform(post("/api/v1/cart/items").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + p + ",\"quantity\":4}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        mvc.perform(post("/api/v1/cart/items").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":99999,\"quantity\":1}"))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/cart/items").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + p + ",\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(put("/api/v1/cart/items/" + p).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isNotFound()); // not in the cart
    }

    @Test
    void guestCartMergeSkipsUnavailableAndClampsToStock() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "100.00", 2);

        mvc.perform(post("/api/v1/cart/merge").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":" + p + ",\"quantity\":9},"
                                + "{\"productId\":99999,\"quantity\":1},{\"productId\":31,\"quantity\":1}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    // ------------------------------------------------------------------ checkout

    @Test
    void cashOnDeliveryOrderIsConfirmedAndReservesStock() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "1000.00", 5);
        addToCart(token, p, 2);

        MvcResult placed = placeOrder(token, key(), "CASH_ON_DELIVERY");
        assertThat(placed.getResponse().getStatus()).isEqualTo(201);
        assertThat(placed.getResponse().getHeader("Location")).contains("/api/v1/orders/");

        String id = orderId(placed);
        mvc.perform(get("/api/v1/orders/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.orderNumber").value(org.hamcrest.Matchers.startsWith("SK-")))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].unitPrice").value(1000.00))
                .andExpect(jsonPath("$.subtotal").value(2000.00))
                .andExpect(jsonPath("$.shippingFee").value(350.00))
                .andExpect(jsonPath("$.total").value(2350.00))
                .andExpect(jsonPath("$.history.length()").value(1))
                .andExpect(jsonPath("$.shippingAddress.country").value("LK"))
                .andExpect(jsonPath("$.shipments.length()").value(1))
                .andExpect(jsonPath("$.shipments[0].soldBy").value("ShopKart"))
                .andExpect(jsonPath("$.shipments[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.shipments[0].items.length()").value(1));

        assertThat(stockOf(admin, p)).isEqualTo(3);
        mvc.perform(get("/api/v1/cart").header("Authorization", token))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void onlinePaymentOrderWaitsForPayment() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "500.00", 5);
        addToCart(token, p, 1);

        String id = orderId(placeOrder(token, key(), "ONLINE"));

        mvc.perform(get("/api/v1/orders/" + id).header("Authorization", token))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void shippingIsFreeForLargeOrders() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "6000.00", 5);
        addToCart(token, p, 2); // 12000 >= 10000

        String id = orderId(placeOrder(token, key(), "CASH_ON_DELIVERY"));

        mvc.perform(get("/api/v1/orders/" + id).header("Authorization", token))
                .andExpect(jsonPath("$.shippingFee").value(0.00))
                .andExpect(jsonPath("$.total").value(12000.00));
    }

    @Test
    void retriedCheckoutReturnsTheSameOrderAndReservesStockOnce() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "100.00", 5);
        addToCart(token, p, 1);
        String key = key();

        MvcResult first = placeOrder(token, key, "CASH_ON_DELIVERY");
        MvcResult second = placeOrder(token, key, "CASH_ON_DELIVERY");

        assertThat(first.getResponse().getStatus()).isEqualTo(201);
        assertThat(second.getResponse().getStatus()).isEqualTo(200);
        assertThat(second.getResponse().getHeader("Idempotent-Replay")).isEqualTo("true");
        assertThat(orderId(second)).isEqualTo(orderId(first));
        assertThat(stockOf(admin, p)).isEqualTo(4);

        // Same key, different request: refused.
        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody("CASH_ON_DELIVERY", "other note")))
                .andExpect(status().isConflict());
    }

    @Test
    void idempotencyKeyIsRequiredAndValidated() throws Exception {
        String token = newCustomer();

        mvc.perform(post("/api/v1/orders").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody("CASH_ON_DELIVERY", "x")))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", "short")
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody("CASH_ON_DELIVERY", "x")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void invalidAddressAndEmptyCartAreRejected() throws Exception {
        String token = newCustomer();

        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key())
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody("CASH_ON_DELIVERY", "x")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Your cart is empty."));

        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":{\"fullName\":\"\",\"phone\":\"abc\",\"line1\":\"x\",\"city\":\"c\"},"
                                + "\"paymentMethod\":\"CASH_ON_DELIVERY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void lastUnitsCannotBeOversoldAndTheLoserKeepsTheirCart() throws Exception {
        String admin = admin();
        String buyerA = newCustomer();
        String buyerB = newCustomer();
        long p = newProduct(admin, "100.00", 2);
        addToCart(buyerA, p, 2);
        addToCart(buyerB, p, 2);

        assertThat(placeOrder(buyerA, key(), "CASH_ON_DELIVERY").getResponse().getStatus()).isEqualTo(201);

        mvc.perform(post("/api/v1/orders").header("Authorization", buyerB).header("Idempotency-Key", key())
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody("CASH_ON_DELIVERY", "x")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Not enough stock")));

        assertThat(stockOf(admin, p)).isZero();
        mvc.perform(get("/api/v1/cart").header("Authorization", buyerB))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasIssues").value(true))
                .andExpect(jsonPath("$.items[0].issue").value("OUT_OF_STOCK"));
    }

    // ------------------------------------------------------------------ ownership and cancellation

    @Test
    void ordersAreVisibleOnlyToTheirOwner() throws Exception {
        String admin = admin();
        String owner = newCustomer();
        String other = newCustomer();
        long p = newProduct(admin, "100.00", 5);
        addToCart(owner, p, 1);
        String id = orderId(placeOrder(owner, key(), "CASH_ON_DELIVERY"));

        mvc.perform(get("/api/v1/orders/" + id).header("Authorization", other)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/orders/" + id + "/cancel").header("Authorization", other))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/orders").header("Authorization", other))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/v1/orders").header("Authorization", owner))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id));
        mvc.perform(get("/api/v1/orders/not-a-uuid").header("Authorization", owner))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancellingRestoresStockExactlyOnce() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "100.00", 5);
        addToCart(token, p, 2);
        String id = orderId(placeOrder(token, key(), "CASH_ON_DELIVERY"));
        assertThat(stockOf(admin, p)).isEqualTo(3);

        mvc.perform(post("/api/v1/orders/" + id + "/cancel").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.history.length()").value(2));
        assertThat(stockOf(admin, p)).isEqualTo(5);

        mvc.perform(post("/api/v1/orders/" + id + "/cancel").header("Authorization", token))
                .andExpect(status().isConflict());
        assertThat(stockOf(admin, p)).isEqualTo(5); // not restored a second time
    }

    // ------------------------------------------------------------------ admin fulfilment and expiry

    @Test
    void adminMovesOrdersThroughTheirLifeCycle() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "100.00", 5);
        addToCart(token, p, 1);
        String id = orderId(placeOrder(token, key(), "CASH_ON_DELIVERY"));

        mvc.perform(get("/api/v1/admin/orders").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/orders/" + id + "/status").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isForbidden());

        // Skipping steps is refused.
        mvc.perform(put("/api/v1/admin/orders/" + id + "/status").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isConflict());

        for (String next : new String[]{"PROCESSING", "SHIPPED"}) {
            mvc.perform(put("/api/v1/admin/orders/" + id + "/status").header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + next + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(next));
        }

        // Customers cannot cancel once it is being shipped.
        mvc.perform(post("/api/v1/orders/" + id + "/cancel").header("Authorization", token))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/v1/admin/orders/" + id + "/status").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\",\"note\":\"Left at gate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.history.length()").value(4))
                .andExpect(jsonPath("$.history[3].note").value("Left at gate"));

        mvc.perform(get("/api/v1/admin/orders?status=DELIVERED").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(org.hamcrest.Matchers.hasItem(id)));
    }

    @Test
    void unpaidOnlineOrdersExpireAndReleaseTheirStock() throws Exception {
        String admin = admin();
        String token = newCustomer();
        long p = newProduct(admin, "100.00", 5);
        addToCart(token, p, 2);
        String id = orderId(placeOrder(token, key(), "ONLINE"));
        assertThat(stockOf(admin, p)).isEqualTo(3);

        int cancelled = orderService.expireUnpaid(Instant.now().plus(Duration.ofHours(1)));

        assertThat(cancelled).isGreaterThanOrEqualTo(1);
        assertThat(stockOf(admin, p)).isEqualTo(5);
        mvc.perform(get("/api/v1/orders/" + id).header("Authorization", token))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.history[1].note").value("Payment not received in time"))
                .andExpect(jsonPath("$.history[1].changedBy").doesNotExist());
    }
}
