package backend.service;

import backend.config.AppProperties;
import backend.exception.ResourceNotFoundException;
import backend.model.Order;
import backend.repository.OrderRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * <b>DEV PROFILE ONLY.</b> Plays the role of PayHere's server so the payment flow can be tried without
 * a PayHere account or a public notify URL. It builds a correctly signed notification and feeds it through
 * the same {@link PaymentService#handleNotification} code path as the real gateway, so signature,
 * amount and idempotency checks are all exercised. The bean does not exist in any other profile.
 */
@Service
@Profile("dev & !prod")
public class DevPaymentSimulator {

    /** Outcome to simulate. */
    public enum Result {
        SUCCESS("2"), FAILED("-2"), CANCELLED("-1");

        private final String statusCode;

        Result(String statusCode) {
            this.statusCode = statusCode;
        }
    }

    private final PaymentService paymentService;
    private final OrderRepository orders;
    private final PayHereSigner signer;
    private final String currencyOverride;
    private final boolean simulatorEnabled;

    public DevPaymentSimulator(PaymentService paymentService, OrderRepository orders, PayHereSigner signer,
                               AppProperties props) {
        this.paymentService = paymentService;
        this.orders = orders;
        this.signer = signer;
        this.simulatorEnabled = props.payments().sandbox() && "1200000".equals(props.payments().merchantId());
        this.currencyOverride = props.catalog().currency();
    }

    /** Simulates a gateway notification for one of the caller's orders. */
    public void simulate(UUID userId, UUID orderId, Result result, String ip) {
        if (!simulatorEnabled) throw new backend.exception.ConflictException("Simulation is disabled for configured merchants.");
        Order order = orders.findById(orderId).filter(o -> o.userId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        String amount = PaymentService.formatAmount(order.total());
        String currency = order.currency() != null ? order.currency() : currencyOverride;

        Map<String, String> params = new LinkedHashMap<>();
        params.put("merchant_id", signer.merchantId());
        params.put("order_id", order.orderNumber());
        params.put("payment_id", "DEV-" + order.orderNumber());
        params.put("payhere_amount", amount);
        params.put("payhere_currency", currency);
        params.put("status_code", result.statusCode);
        params.put("md5sig", signer.notificationSignature(signer.merchantId(), order.orderNumber(), amount, currency,
                result.statusCode));
        paymentService.handleNotification(params, ip);
    }
}
