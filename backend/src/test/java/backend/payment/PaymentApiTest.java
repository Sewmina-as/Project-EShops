package backend.payment;

import backend.config.AppProperties;
import backend.service.OrderService;
import backend.service.PayHereSigner;
import backend.support.ApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of PayHere payments: signed checkout form, notification verification (forged,
 * wrong amount, duplicate, retry after failure, late payment after expiry) and admin overview.
 * The dev-only simulator plays PayHere's server using the same signature code path.
 */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@AutoConfigureMockMvc
class PaymentApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PayHereSigner signer;
    @Autowired
    private AppProperties props;
    @Autowired
    private OrderService orderService;

    private ApiClient api() {
        return new ApiClient(mvc);
    }

    /** Creates an ONLINE order (1000 x 2 + 350 shipping = 2350.00) and returns {bearer, orderId}. */
    private String[] onlineOrder(ApiClient api, String admin) throws Exception {
        String bearer = api.newCustomer().bearer();
        long product = api.newProduct(admin, "1000.00", 5);
        api.addToCart(bearer, product, 2);
        return new String[]{bearer, api.placeOrder(bearer, "ONLINE")};
    }

    private void simulate(String bearer, String orderId, String result) throws Exception {
        mvc.perform(post("/api/v1/dev/payments/orders/" + orderId + "/simulate?result=" + result)
                        .header("Authorization", bearer))
                .andExpect(status().isNoContent());
    }

    // ------------------------------------------------------------------ checkout form

    @Test
    void checkoutReturnsASignedFormAndNeverTheSecret() throws Exception {
        ApiClient api = api();
        String[] order = onlineOrder(api, api.admin());
        String orderNumber = api.orderNumber(order[0], order[1]);

        mvc.perform(post("/api/v1/payments/orders/" + order[1] + "/checkout").header("Authorization", order[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").value("https://sandbox.payhere.lk/pay/checkout"))
                .andExpect(jsonPath("$.method").value("POST"))
                .andExpect(jsonPath("$.fields.merchant_id").value(props.payments().merchantId()))
                .andExpect(jsonPath("$.fields.order_id").value(orderNumber))
                .andExpect(jsonPath("$.fields.amount").value("2350.00"))
                .andExpect(jsonPath("$.fields.currency").value("LKR"))
                .andExpect(jsonPath("$.fields.notify_url").value(props.payments().notifyUrl()))
                .andExpect(jsonPath("$.fields.hash").value(signer.checkoutHash(orderNumber, "2350.00", "LKR")))
                .andExpect(content().string(not(containsString(props.payments().merchantSecret()))));
    }

    @Test
    void checkoutIsRefusedForOtherUsersCodOrdersAndAnonymousCallers() throws Exception {
        ApiClient api = api();
        String admin = api.admin();
        String[] online = onlineOrder(api, admin);
        String stranger = api.newCustomer().bearer();

        mvc.perform(post("/api/v1/payments/orders/" + online[1] + "/checkout").header("Authorization", stranger))
                .andExpect(status().isNotFound());

        long product = api.newProduct(admin, "500.00", 5);
        api.addToCart(online[0], product, 1);
        String cod = api.placeOrder(online[0], "CASH_ON_DELIVERY");
        mvc.perform(post("/api/v1/payments/orders/" + cod + "/checkout").header("Authorization", online[0]))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/v1/payments/orders/" + online[1] + "/checkout")).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ notifications

    @Test
    void successfulPaymentConfirmsTheOrderAndDuplicatesAreHarmless() throws Exception {
        ApiClient api = api();
        String[] order = onlineOrder(api, api.admin());

        simulate(order[0], order[1], "SUCCESS");
        simulate(order[0], order[1], "SUCCESS"); // PayHere may notify more than once

        mvc.perform(get("/api/v1/orders/" + order[1]).header("Authorization", order[0]))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.history.length()").value(2));
        mvc.perform(get("/api/v1/payments/orders/" + order[1]).header("Authorization", order[0]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$[0].amount").value(2350.00));
    }

    @Test
    void failedPaymentLeavesTheOrderPayableAndALaterSuccessConfirmsIt() throws Exception {
        ApiClient api = api();
        String[] order = onlineOrder(api, api.admin());

        simulate(order[0], order[1], "FAILED");
        mvc.perform(get("/api/v1/orders/" + order[1]).header("Authorization", order[0]))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        mvc.perform(get("/api/v1/payments/orders/" + order[1]).header("Authorization", order[0]))
                .andExpect(jsonPath("$[0].status").value("FAILED"));

        simulate(order[0], order[1], "SUCCESS");
        mvc.perform(get("/api/v1/orders/" + order[1]).header("Authorization", order[0]))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void genuineNotificationWorksWithoutLoginAsPayHereSendsIt() throws Exception {
        ApiClient api = api();
        String[] order = onlineOrder(api, api.admin());
        String orderNumber = api.orderNumber(order[0], order[1]);
        String merchant = props.payments().merchantId();

        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("merchant_id", merchant).param("order_id", orderNumber)
                        .param("payment_id", "320025156250").param("payhere_amount", "2350.00")
                        .param("payhere_currency", "LKR").param("status_code", "2")
                        .param("md5sig", signer.notificationSignature(merchant, orderNumber, "2350.00", "LKR", "2")))
                .andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(api.orderStatus(order[0], order[1])).isEqualTo("CONFIRMED");
    }

    @Test
    void replayedSuccessPreservesChargeback() throws Exception {
        ApiClient api = api();
        String[] order = onlineOrder(api, api.admin());
        String orderNumber = api.orderNumber(order[0], order[1]);
        String merchant = props.payments().merchantId();

        for (String code : new String[]{"2", "-3", "2"}) {
            mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .param("merchant_id", merchant).param("order_id", orderNumber)
                            .param("payment_id", "DISPUTE-" + orderNumber).param("payhere_amount", "2350.00")
                            .param("payhere_currency", "LKR").param("status_code", code)
                            .param("md5sig", signer.notificationSignature(merchant, orderNumber, "2350.00", "LKR", code)))
                    .andExpect(status().isOk());
        }

        mvc.perform(get("/api/v1/payments/orders/" + order[1]).header("Authorization", order[0]))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("CHARGEDBACK"));
    }

    @Test
    void forgedWrongAmountAndIncompleteNotificationsAreRejected() throws Exception {
        ApiClient api = api();
        String[] order = onlineOrder(api, api.admin());
        String orderNumber = api.orderNumber(order[0], order[1]);
        String merchant = props.payments().merchantId();

        // 1. Forged signature.
        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("merchant_id", merchant).param("order_id", orderNumber)
                        .param("payhere_amount", "2350.00").param("payhere_currency", "LKR")
                        .param("status_code", "2").param("md5sig", "0".repeat(32)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        // 2. Correctly signed, but for less money than the order costs.
        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("merchant_id", merchant).param("order_id", orderNumber)
                        .param("payhere_amount", "1.00").param("payhere_currency", "LKR").param("status_code", "2")
                        .param("md5sig", signer.notificationSignature(merchant, orderNumber, "1.00", "LKR", "2")))
                .andExpect(status().isBadRequest());

        // 3. Missing fields.
        mvc.perform(post("/api/v1/payments/payhere/notify").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("order_id", orderNumber))
                .andExpect(status().isBadRequest());

        org.assertj.core.api.Assertions.assertThat(api.orderStatus(order[0], order[1])).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void paymentArrivingAfterTheOrderExpiredIsRecordedAndFlaggedForRefund() throws Exception {
        ApiClient api = api();
        String admin = api.admin();
        String[] order = onlineOrder(api, admin);

        orderService.expireUnpaid(Instant.now().plus(Duration.ofHours(1)));
        org.assertj.core.api.Assertions.assertThat(api.orderStatus(order[0], order[1])).isEqualTo("CANCELLED");

        simulate(order[0], order[1], "SUCCESS");

        org.assertj.core.api.Assertions.assertThat(api.orderStatus(order[0], order[1])).isEqualTo("CANCELLED");
        mvc.perform(get("/api/v1/admin/payments?status=SUCCESS&size=100").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].note", hasItem(containsString("refund required"))));
    }

    @Test
    void adminPaymentOverviewIsForAdminsOnly() throws Exception {
        ApiClient api = api();
        mvc.perform(get("/api/v1/admin/payments").header("Authorization", api.newCustomer().bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/payments")).andExpect(status().isUnauthorized());
    }
}
