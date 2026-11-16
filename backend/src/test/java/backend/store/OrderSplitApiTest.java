package backend.store;

import backend.support.ApiClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of order splitting: one checkout, one payment, one shipment per seller; vendors see and move
 * only their own shipment; the order status follows from its shipments; cancellations release only the right stock.
 */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class OrderSplitApiTest {

    @Autowired
    private MockMvc mvc;

    /** Everything one scenario needs: admin, two vendors with a product each, a platform product and a customer. */
    private record Scenario(ApiClient api, String admin, ApiClient.Vendor a, ApiClient.Vendor b, long platformProduct,
                            long aProduct, long bProduct, String customer) {
    }

    private Scenario scenario() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Vendor a = api.newVendor(admin);
        ApiClient.Vendor b = api.newVendor(admin);
        return new Scenario(api, admin, a, b, api.newProduct(admin, "200.00", 5),
                api.newVendorProduct(a.bearer(), "1000.00", 5), api.newVendorProduct(b.bearer(), "500.00", 5),
                api.newCustomer().bearer());
    }

    /** Puts 1 platform item, 2 of A's and 1 of B's into the cart and checks out. */
    private String checkout(Scenario s, String paymentMethod) throws Exception {
        s.api().addToCart(s.customer(), s.platformProduct(), 1);
        s.api().addToCart(s.customer(), s.aProduct(), 2);
        s.api().addToCart(s.customer(), s.bProduct(), 1);
        return s.api().placeOrder(s.customer(), paymentMethod);
    }

    private String vendorShipmentPath(String orderId, String shipmentId) {
        return "/api/v1/vendor/orders/" + orderId + "/shipments/" + shipmentId + "/status";
    }

    private void expectOrderStatus(Scenario s, String orderId, String status) throws Exception {
        assertThat(s.api().orderStatus(s.customer(), orderId)).isEqualTo(status);
    }

    // ------------------------------------------------------------------ placement and payment

    @Test
    void oneCheckoutBecomesOneOrderWithOneShipmentPerSellerAndOnePayment() throws Exception {
        Scenario s = scenario();
        String orderId = checkout(s, "ONLINE");

        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.shipments.length()").value(3))
                .andExpect(jsonPath("$.shipments[*].soldBy",
                        containsInAnyOrder("ShopKart", s.a().storeName(), s.b().storeName())))
                .andExpect(jsonPath("$.shipments[*].status",
                        containsInAnyOrder("PENDING_PAYMENT", "PENDING_PAYMENT", "PENDING_PAYMENT")))
                .andExpect(jsonPath("$.subtotal").value(2700.00))   // 200 + 2 x 1000 + 500
                .andExpect(jsonPath("$.shippingFee").value(350.00)) // charged once per order
                .andExpect(jsonPath("$.total").value(3050.00));

        // The customer pays once, for the whole order.
        mvc.perform(post("/api/v1/dev/payments/orders/" + orderId + "/simulate?result=SUCCESS")
                .header("Authorization", s.customer())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/payments/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(3050.00))
                .andExpect(jsonPath("$[0].status").value("SUCCESS"));
        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.shipments[*].status", containsInAnyOrder("CONFIRMED", "CONFIRMED", "CONFIRMED")));
    }

    // ------------------------------------------------------------------ what vendors can see

    @Test
    void vendorsSeeOnlyTheirOwnPartOfAnOrder() throws Exception {
        Scenario s = scenario();
        String orderId = checkout(s, "CASH_ON_DELIVERY");
        ApiClient.Vendor outsider = s.api().newVendor(s.admin());

        mvc.perform(get("/api/v1/vendor/orders").header("Authorization", s.a().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].orderId").value(orderId))
                .andExpect(jsonPath("$.items[0].itemCount").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(2000.00))
                .andExpect(jsonPath("$.items[0].status").value("CONFIRMED"));

        mvc.perform(get("/api/v1/vendor/orders/" + orderId).header("Authorization", s.a().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.shippingAddress.fullName").value("Test Buyer"))
                .andExpect(jsonPath("$.shippingAddress.phone").exists())
                .andExpect(content().string(not(containsString("customerId"))))
                .andExpect(content().string(not(containsString("\"total\""))))
                .andExpect(content().string(not(containsString("changedBy"))));

        mvc.perform(get("/api/v1/vendor/orders/" + orderId).header("Authorization", s.b().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(500.00));
        mvc.perform(get("/api/v1/vendor/orders/" + orderId).header("Authorization", outsider.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/vendor/orders?status=SHIPPED").header("Authorization", s.a().bearer()))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/v1/vendor/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ fulfilment

    @Test
    void vendorsMoveOnlyTheirOwnShipmentAndTheOrderStatusFollows() throws Exception {
        Scenario s = scenario();
        String orderId = checkout(s, "CASH_ON_DELIVERY");
        String platformShipment = s.api().shipmentId(s.customer(), orderId, "ShopKart");
        String aShipment = s.api().shipmentId(s.customer(), orderId, s.a().storeName());
        String bShipment = s.api().shipmentId(s.customer(), orderId, s.b().storeName());
        expectOrderStatus(s, orderId, "CONFIRMED");

        // Rules: wrong owner, wrong target, skipped step.
        mvc.perform(put(vendorShipmentPath(orderId, aShipment)).header("Authorization", s.b().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put(vendorShipmentPath(orderId, aShipment)).header("Authorization", s.a().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(vendorShipmentPath(orderId, aShipment)).header("Authorization", s.a().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put(vendorShipmentPath(orderId, platformShipment)).header("Authorization", s.a().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isNotFound()); // the platform's shipment is not a vendor's

        // Vendor A prepares and ships: the order is "processing" until everyone has shipped.
        s.api().setShipmentStatus(s.a().bearer(), vendorShipmentPath(orderId, aShipment), "PROCESSING");
        expectOrderStatus(s, orderId, "PROCESSING");
        mvc.perform(put(vendorShipmentPath(orderId, aShipment)).header("Authorization", s.a().bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPED\",\"trackingNumber\":\"TRK 123\",\"note\":\"Handed to courier\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingNumber").value("TRK 123"))
                .andExpect(jsonPath("$.status").value("SHIPPED"));
        expectOrderStatus(s, orderId, "PROCESSING");

        s.api().setShipmentStatus(s.b().bearer(), vendorShipmentPath(orderId, bShipment), "PROCESSING");
        s.api().setShipmentStatus(s.b().bearer(), vendorShipmentPath(orderId, bShipment), "SHIPPED");
        expectOrderStatus(s, orderId, "PROCESSING"); // the platform's own shipment has not shipped yet

        String adminPlatformPath = "/api/v1/admin/orders/" + orderId + "/shipments/" + platformShipment + "/status";
        s.api().setShipmentStatus(s.admin(), adminPlatformPath, "PROCESSING");
        s.api().setShipmentStatus(s.admin(), adminPlatformPath, "SHIPPED");
        expectOrderStatus(s, orderId, "SHIPPED");

        // Customers see the tracking number on their order.
        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(jsonPath("$.shipments[?(@.id=='" + aShipment + "')].trackingNumber")
                        .value(org.hamcrest.Matchers.hasItem("TRK 123")));

        s.api().setShipmentStatus(s.a().bearer(), vendorShipmentPath(orderId, aShipment), "DELIVERED");
        s.api().setShipmentStatus(s.b().bearer(), vendorShipmentPath(orderId, bShipment), "DELIVERED");
        expectOrderStatus(s, orderId, "SHIPPED");
        s.api().setShipmentStatus(s.admin(), adminPlatformPath, "DELIVERED");
        expectOrderStatus(s, orderId, "DELIVERED");

        // Overall history only records changes of the overall status: confirmed, processing, shipped, delivered.
        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(jsonPath("$.history.length()").value(4));
    }

    // ------------------------------------------------------------------ cancellation

    @Test
    void aVendorCancellingReleasesOnlyTheirStockAndTheOrderCancelsWhenEveryoneCancels() throws Exception {
        Scenario s = scenario();
        s.api().addToCart(s.customer(), s.aProduct(), 2);
        s.api().addToCart(s.customer(), s.bProduct(), 1);
        String orderId = s.api().placeOrder(s.customer(), "CASH_ON_DELIVERY");
        String aShipment = s.api().shipmentId(s.customer(), orderId, s.a().storeName());
        String bShipment = s.api().shipmentId(s.customer(), orderId, s.b().storeName());
        assertThat(s.api().stockOf(s.admin(), s.aProduct())).isEqualTo(3);
        assertThat(s.api().stockOf(s.admin(), s.bProduct())).isEqualTo(4);

        s.api().setShipmentStatus(s.a().bearer(), vendorShipmentPath(orderId, aShipment), "CANCELLED");

        assertThat(s.api().stockOf(s.admin(), s.aProduct())).isEqualTo(5);
        assertThat(s.api().stockOf(s.admin(), s.bProduct())).isEqualTo(4);
        expectOrderStatus(s, orderId, "CONFIRMED"); // B still has to ship
        mvc.perform(put(vendorShipmentPath(orderId, aShipment)).header("Authorization", s.a().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isConflict());

        s.api().setShipmentStatus(s.b().bearer(), vendorShipmentPath(orderId, bShipment), "CANCELLED");

        assertThat(s.api().stockOf(s.admin(), s.bProduct())).isEqualTo(5);
        expectOrderStatus(s, orderId, "CANCELLED");
    }

    @Test
    void cancellingAPaidShipmentIsFlaggedForAPartialRefund() throws Exception {
        Scenario s = scenario();
        s.api().addToCart(s.customer(), s.aProduct(), 1);
        s.api().addToCart(s.customer(), s.bProduct(), 1);
        String orderId = s.api().placeOrder(s.customer(), "ONLINE");
        mvc.perform(post("/api/v1/dev/payments/orders/" + orderId + "/simulate?result=SUCCESS")
                .header("Authorization", s.customer())).andExpect(status().isNoContent());
        String aShipment = s.api().shipmentId(s.customer(), orderId, s.a().storeName());

        s.api().setShipmentStatus(s.a().bearer(), vendorShipmentPath(orderId, aShipment), "CANCELLED");

        MvcResult order = mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(jsonPath("$.status").value("CONFIRMED")).andReturn();
        List<String> notes = JsonPath.read(order.getResponse().getContentAsString(), "$.history[*].note");
        assertThat(notes).anyMatch(n -> n != null && n.contains("Partial refund of 1000.00 LKR required"));
    }

    @Test
    void customerCancellationCancelsEveryShipmentAndReleasesAllStock() throws Exception {
        Scenario s = scenario();
        String orderId = checkout(s, "CASH_ON_DELIVERY");
        assertThat(s.api().stockOf(s.admin(), s.platformProduct())).isEqualTo(4);
        assertThat(s.api().stockOf(s.admin(), s.aProduct())).isEqualTo(3);

        mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", s.customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.shipments[*].status",
                        containsInAnyOrder("CANCELLED", "CANCELLED", "CANCELLED")));

        assertThat(s.api().stockOf(s.admin(), s.platformProduct())).isEqualTo(5);
        assertThat(s.api().stockOf(s.admin(), s.aProduct())).isEqualTo(5);
        assertThat(s.api().stockOf(s.admin(), s.bProduct())).isEqualTo(5);
    }

    @Test
    void anAdminMovesAllShipmentsAtOnceButCannotCancelWhatHasAlreadyShipped() throws Exception {
        Scenario s = scenario();
        String orderId = checkout(s, "CASH_ON_DELIVERY");
        String aShipment = s.api().shipmentId(s.customer(), orderId, s.a().storeName());

        s.api().setOrderStatus(s.admin(), orderId, "PROCESSING");
        mvc.perform(get("/api/v1/orders/" + orderId).header("Authorization", s.customer()))
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.shipments[*].status",
                        containsInAnyOrder("PROCESSING", "PROCESSING", "PROCESSING")));

        s.api().setShipmentStatus(s.a().bearer(), vendorShipmentPath(orderId, aShipment), "SHIPPED");
        mvc.perform(put("/api/v1/admin/orders/" + orderId + "/status").header("Authorization", s.admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void aSuspendedSellersProductsCannotBeBoughtButExistingOrdersCanStillBeHandledByAnAdmin() throws Exception {
        Scenario s = scenario();
        String orderId = checkout(s, "CASH_ON_DELIVERY");
        String aShipment = s.api().shipmentId(s.customer(), orderId, s.a().storeName());

        mvc.perform(put("/api/v1/admin/stores/" + s.a().storeId() + "/status").header("Authorization", s.admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}")).andExpect(status().isOk());

        // New purchases of the suspended store's products are refused (the product is hidden and not addable).
        mvc.perform(post("/api/v1/cart/items").header("Authorization", s.customer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + s.aProduct() + ",\"quantity\":1}"))
                .andExpect(status().isNotFound());
        // The vendor's tokens are revoked, so the vendor can no longer ship; the administrator steps in.
        mvc.perform(put(vendorShipmentPath(orderId, aShipment)).header("Authorization", s.a().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PROCESSING\"}"))
                .andExpect(status().isUnauthorized());
        s.api().setShipmentStatus(s.admin(), "/api/v1/admin/orders/" + orderId + "/shipments/" + aShipment + "/status",
                "PROCESSING");
    }
}
