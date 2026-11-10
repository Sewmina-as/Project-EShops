package backend.support;

import backend.config.DevDataSeeder;
import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Small helper for end-to-end tests: registers customers, logs in, creates products and drives
 * orders through the real HTTP API. Every helper asserts the expected status so a broken setup fails loudly.
 */
public class ApiClient {

    public static final String PASSWORD = "Str0ngPassw0rd!";

    /** A registered customer and a ready-to-use Authorization header value. */
    public record Customer(String email, String bearer) {
    }

    /** Both tokens of a login. */
    public record Session(String bearer, String refreshToken) {
    }

    /** A vendor whose store has been approved; {@code bearer} already carries the VENDOR role. */
    public record Vendor(String email, String bearer, String storeId, String slug, String storeName) {
    }

    private final MockMvc mvc;

    public ApiClient(MockMvc mvc) {
        this.mvc = mvc;
    }

    public Customer newCustomer() throws Exception {
        return newCustomer("Buyer");
    }

    public Customer newCustomer(String fullName) throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"fullName\":\""
                                + fullName + "\"}"))
                .andExpect(status().isCreated());
        return new Customer(email, login(email, PASSWORD));
    }

    public Session loginSession(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        String body = r.getResponse().getContentAsString();
        return new Session("Bearer " + JsonPath.<String>read(body, "$.accessToken"),
                JsonPath.read(body, "$.refreshToken"));
    }

    public String login(String email, String password) throws Exception {
        return loginSession(email, password).bearer();
    }

    public String admin() throws Exception {
        return login(DevDataSeeder.ADMIN_EMAIL, DevDataSeeder.DEV_PASSWORD);
    }

    /** Creates a product through the admin API and returns its id. */
    public long newProduct(String adminBearer, String price, int stock) throws Exception {
        String body = """
                {"name":"Test product %s","description":"d","brand":"B","price":%s,"categoryId":1,
                 "imageUrl":"https://picsum.photos/seed/t/400/400","stock":%d}
                """.formatted(UUID.randomUUID(), price, stock);
        MvcResult r = mvc.perform(post("/api/v1/admin/products").header("Authorization", adminBearer)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    public void addToCart(String bearer, long productId, int quantity) throws Exception {
        mvc.perform(post("/api/v1/cart/items").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + productId + ",\"quantity\":" + quantity + "}")).andExpect(status().isOk());
    }

    /** Checks out the current cart and returns the new order's id. */
    public String placeOrder(String bearer, String paymentMethod) throws Exception {
        String body = """
                {"shippingAddress":{"fullName":"Test Buyer","phone":"+94 77 123 4567","line1":"12 Galle Road",
                 "city":"Colombo","country":"LK"},"paymentMethod":"%s"}
                """.formatted(paymentMethod);
        MvcResult r = mvc.perform(post("/api/v1/orders").header("Authorization", bearer)
                        .header("Idempotency-Key", "key-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    }

    public String orderNumber(String bearer, String orderId) throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.orderNumber");
    }

    public String orderStatus(String bearer, String orderId) throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.status");
    }

    public void setOrderStatus(String adminBearer, String orderId, String status) throws Exception {
        mvc.perform(put("/api/v1/admin/orders/" + orderId + "/status").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    /** Buys the product with cash on delivery and has an admin deliver it (unlocks reviews). */
    public void buyAndDeliver(String adminBearer, String customerBearer, long productId) throws Exception {
        addToCart(customerBearer, productId, 1);
        String orderId = placeOrder(customerBearer, "CASH_ON_DELIVERY");
        for (String next : new String[]{"PROCESSING", "SHIPPED", "DELIVERED"}) {
            setOrderStatus(adminBearer, orderId, next);
        }
        assertThat(orderStatus(customerBearer, orderId)).isEqualTo("DELIVERED");
    }

    /** Registers a customer, applies for a store, has the admin approve it and logs in again (to get the VENDOR role). */
    public Vendor newVendor(String adminBearer) throws Exception {
        Customer customer = newCustomer("Vendor Person");
        String name = "Test Store " + UUID.randomUUID().toString().substring(0, 8);
        MvcResult applied = mvc.perform(post("/api/v1/vendor/store").header("Authorization", customer.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"A test store\"}"))
                .andExpect(status().isCreated()).andReturn();
        String body = applied.getResponse().getContentAsString();
        String storeId = JsonPath.read(body, "$.id");
        String slug = JsonPath.read(body, "$.slug");
        mvc.perform(put("/api/v1/admin/stores/" + storeId + "/status").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk());
        return new Vendor(customer.email(), login(customer.email(), PASSWORD), storeId, slug, name);
    }

    /** Creates a product in the vendor's store and returns its id. */
    public long newVendorProduct(String vendorBearer, String price, int stock) throws Exception {
        String body = """
                {"name":"Vendor product %s","description":"d","brand":"B","price":%s,"categoryId":1,
                 "imageUrl":"https://picsum.photos/seed/v/400/400","stock":%d}
                """.formatted(UUID.randomUUID(), price, stock);
        MvcResult r = mvc.perform(post("/api/v1/vendor/products").header("Authorization", vendorBearer)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    public int stockOf(String adminBearer, long productId) throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/admin/products/" + productId).header("Authorization", adminBearer))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.stock");
    }

    /** @return the id of the order's shipment sold by {@code soldBy} */
    public String shipmentId(String customerBearer, String orderId, String soldBy) throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", customerBearer))
                .andExpect(status().isOk()).andReturn();
        java.util.List<String> ids = JsonPath.read(r.getResponse().getContentAsString(),
                "$.shipments[?(@.soldBy=='" + soldBy + "')].id");
        assertThat(ids).hasSize(1);
        return ids.get(0);
    }

    public void setShipmentStatus(String bearer, String path, String status) throws Exception {
        mvc.perform(put(path).header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }
}
