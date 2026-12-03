package backend.service;

import backend.config.AppProperties;
import backend.dto.PageResponse;
import backend.dto.PaymentCheckoutResponse;
import backend.dto.PaymentResponse;
import backend.exception.BadRequestException;
import backend.exception.ConflictException;
import backend.exception.ResourceNotFoundException;
import backend.model.Order;
import backend.model.OrderStatus;
import backend.model.Payment;
import backend.model.PaymentMethod;
import backend.model.PaymentStatus;
import backend.model.ShippingAddress;
import backend.observability.BusinessMetrics;
import backend.repository.OrderRepository;
import backend.repository.PageResult;
import backend.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Online payments through PayHere.
 *
 * <h2>Flow</h2>
 * <ol>
 *   <li>The customer places an ONLINE order (status PENDING_PAYMENT, stock reserved).</li>
 *   <li>{@link #startCheckout} returns the signed form fields; the browser posts them to PayHere.</li>
 *   <li>PayHere calls our notify URL server-to-server. {@link #handleNotification} verifies the signature,
 *       merchant id, amount and currency, then confirms the order. The browser redirect alone is never trusted.</li>
 * </ol>
 * A chargeback supersedes success for the same attempt. Replayed notifications preserve a dispute, and a
 * payment that arrives after the order was cancelled is recorded and flagged for refund.
 */
@Service
public class PaymentService {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");
    private static final String SANDBOX_URL = "https://sandbox.payhere.lk/pay/checkout";
    private static final String LIVE_URL = "https://www.payhere.lk/pay/checkout";

    private final PaymentRepository payments;
    private final OrderRepository orders;
    private final OrderService orderService;
    private final UserService userService;
    private final PayHereSigner signer;
    private final AppProperties.Payments settings;
    private final BusinessMetrics metrics;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, OrderRepository orders, OrderService orderService,
                          UserService userService, PayHereSigner signer, AppProperties props,
                          BusinessMetrics metrics, Clock clock) {
        this.payments = payments;
        this.orders = orders;
        this.orderService = orderService;
        this.userService = userService;
        this.signer = signer;
        this.settings = props.payments();
        this.metrics = metrics;
        this.clock = clock;
    }

    /**
     * Prepares the PayHere checkout form for an unpaid online order of the caller.
     *
     * @throws ResourceNotFoundException if the order is not the caller's
     * @throws ConflictException         if the order is not an online order waiting for payment
     */
    @Transactional
    public PaymentCheckoutResponse startCheckout(UUID userId, UUID orderId) {
        Order order = orders.findByIdForPayment(orderId).filter(o -> o.userId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        if (order.paymentMethod() != PaymentMethod.ONLINE || order.status() != OrderStatus.PENDING_PAYMENT) {
            throw new ConflictException("This order is not waiting for an online payment.");
        }

        Instant now = clock.instant();
        Payment payment = payments.findByOrderId(orderId).stream()
                .filter(p -> p.status() == PaymentStatus.INITIATED).findFirst()
                .orElseGet(() -> new Payment(UUID.randomUUID(), orderId, userId, order.total(), order.currency(),
                        PaymentStatus.INITIATED, null, null, null, now, now));
        payments.save(payment.withResult(PaymentStatus.INITIATED, null, null, null, now));
        audit.info("event=PAYMENT_INITIATED orderId={} paymentId={} userId={}", orderId, payment.id(), userId);

        String amount = formatAmount(order.total());
        ShippingAddress a = order.shippingAddress();
        String[] name = splitName(a.fullName());

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant_id", signer.merchantId());
        fields.put("return_url", settings.returnUrl());
        fields.put("cancel_url", settings.cancelUrl());
        fields.put("notify_url", settings.notifyUrl());
        fields.put("order_id", order.orderNumber());
        fields.put("items", "ShopKart order " + order.orderNumber());
        fields.put("currency", order.currency());
        fields.put("amount", amount);
        fields.put("first_name", name[0]);
        fields.put("last_name", name[1]);
        fields.put("email", userService.getById(userId).getEmail());
        fields.put("phone", a.phone());
        fields.put("address", a.line1());
        fields.put("city", a.city());
        fields.put("country", "LK".equals(a.country()) ? "Sri Lanka" : a.country());
        fields.put("hash", signer.checkoutHash(order.orderNumber(), amount, order.currency()));

        return new PaymentCheckoutResponse(settings.sandbox() ? SANDBOX_URL : LIVE_URL, "POST", fields);
    }

    /**
     * Processes a PayHere server notification.
     *
     * @param params the form parameters PayHere posted
     * @throws BadRequestException       if the notification is malformed, forged or inconsistent with the order
     * @throws ResourceNotFoundException if the order reference is unknown
     */
    @Transactional
    public void handleNotification(Map<String, String> params, String ip) {
        String merchantId = params.get("merchant_id");
        String orderRef = params.get("order_id");
        String amount = params.get("payhere_amount");
        String currency = params.get("payhere_currency");
        String statusCode = params.get("status_code");
        String signature = params.get("md5sig");
        String gatewayPaymentId = params.get("payment_id");
        if (merchantId == null || orderRef == null || amount == null || currency == null || statusCode == null
                || signature == null) {
            throw new BadRequestException("Invalid notification.");
        }

        // 1. Authenticity: nothing below is trusted unless the signature matches.
        if (!signer.verifyNotification(merchantId, orderRef, amount, currency, statusCode, signature)
                || !merchantId.equals(signer.merchantId())) {
            metrics.paymentRejected("signature");
            audit.warn("event=PAYMENT_SIGNATURE_INVALID ip={} orderRef={}", ip, safe(orderRef));
            throw new BadRequestException("Invalid notification.");
        }

        // 2. Consistency with our own records.
        Order order = orders.findByNumberForPayment(orderRef)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderRef));
        BigDecimal paid;
        try {
            paid = new BigDecimal(amount);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid notification.");
        }
        if (paid.compareTo(order.total()) != 0 || !currency.equals(order.currency())) {
            metrics.paymentRejected("amount");
            audit.warn("event=PAYMENT_AMOUNT_MISMATCH orderId={} expected={} {} received={} {}", order.id(),
                    order.total(), order.currency(), paid, safe(currency));
            throw new BadRequestException("Invalid notification.");
        }

        PaymentStatus status = mapStatus(statusCode);
        Instant now = clock.instant();
        Payment payment = findOrCreatePayment(order, gatewayPaymentId, now);

        if (payment.status() == PaymentStatus.CHARGEDBACK
                || (payment.status() == PaymentStatus.SUCCESS && status != PaymentStatus.CHARGEDBACK)) {
            audit.info("event=PAYMENT_DUPLICATE_NOTIFICATION orderId={} status={}", order.id(), status);
            return; // never downgrade a successful payment
        }

        String note = null;
        if (status == PaymentStatus.SUCCESS) {
            // PostgreSQL commits the order change and payment result together.
            OrderService.PaymentOutcome outcome = orderService.confirmPayment(order.id(), gatewayPaymentId);
            if (outcome == OrderService.PaymentOutcome.ORDER_CANCELLED) {
                note = "Payment received after the order was cancelled; refund required.";
                audit.warn("event=PAYMENT_ON_CANCELLED_ORDER orderId={} paymentId={} action=refund_required",
                        order.id(), payment.id());
            }
        } else if (status == PaymentStatus.CHARGEDBACK) {
            note = "Chargeback reported by the gateway; review required.";
            audit.warn("event=PAYMENT_CHARGEBACK orderId={} paymentId={}", order.id(), payment.id());
        }
        payments.save(payment.withResult(status, gatewayPaymentId, statusCode, note, now));
        metrics.payment(status.name());
        audit.info("event=PAYMENT_{} orderId={} paymentId={}", status, order.id(), payment.id());
    }

    /** The caller's payment attempts for one of their orders, newest first. */
    public List<PaymentResponse> listForOrder(UUID userId, UUID orderId) {
        orders.findById(orderId).filter(o -> o.userId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        return payments.findByOrderId(orderId).stream().map(PaymentResponse::from).toList();
    }

    /** All payments for administrators (for example SUCCESS entries with a refund note). */
    public PageResponse<PaymentResponse> listAll(PaymentStatus status, int page, int size) {
        PageResult<Payment> result = payments.search(status, page, size);
        return PageResponse.of(result.items().stream().map(PaymentResponse::from).toList(), page, size,
                result.totalItems());
    }

    // ------------------------------------------------------------------ helpers

    private Payment findOrCreatePayment(Order order, String gatewayPaymentId, Instant now) {
        List<Payment> existing = payments.findByOrderId(order.id());
        if (gatewayPaymentId != null) {
            for (Payment p : existing) {
                if (gatewayPaymentId.equals(p.gatewayPaymentId())) {
                    return p;
                }
            }
        }
        for (Payment p : existing) {
            if (p.gatewayPaymentId() == null && !p.status().isFinal()) {
                return p;
            }
        }
        return new Payment(UUID.randomUUID(), order.id(), order.userId(), order.total(), order.currency(),
                PaymentStatus.INITIATED, null, null, null, now, now);
    }

    private static PaymentStatus mapStatus(String statusCode) {
        return switch (statusCode) {
            case "2" -> PaymentStatus.SUCCESS;
            case "0" -> PaymentStatus.PENDING;
            case "-1" -> PaymentStatus.CANCELLED;
            case "-2" -> PaymentStatus.FAILED;
            case "-3" -> PaymentStatus.CHARGEDBACK;
            default -> throw new BadRequestException("Invalid notification.");
        };
    }

    /** Two decimals, as PayHere requires inside signatures. */
    static String formatAmount(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String[] splitName(String fullName) {
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space < 0 ? new String[]{trimmed, "-"} : new String[]{trimmed.substring(0, space),
                trimmed.substring(space + 1).trim()};
    }

    /** Keeps attacker-controlled text from forging log lines. */
    private static String safe(String value) {
        return value == null ? "null" : value.replaceAll("\\p{Cntrl}", "_");
    }
}
