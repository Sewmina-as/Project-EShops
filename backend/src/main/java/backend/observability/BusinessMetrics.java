package backend.observability;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * The shop's own metrics, exported at {@code /actuator/prometheus} next to the JVM and HTTP metrics.
 * Counters only carry low-cardinality tags (never user ids, emails or order numbers).
 *
 * <ul>
 *   <li>{@code shopkart_orders_placed_total{payment_method}}</li>
 *   <li>{@code shopkart_orders_status_changes_total{status}}</li>
 *   <li>{@code shopkart_checkout_replays_total}, {@code shopkart_stock_shortfalls_total}</li>
 *   <li>{@code shopkart_payments_total{status}}, {@code shopkart_payments_rejected_total{reason}}</li>
 *   <li>{@code shopkart_logins_total{result}}, {@code shopkart_account_lockouts_total}</li>
 *   <li>{@code shopkart_rate_limited_total{group}}</li>
 * </ul>
 */
@Component
public class BusinessMetrics {

    private final MeterRegistry registry;

    public BusinessMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void orderPlaced(String paymentMethod) {
        registry.counter("shopkart.orders.placed", "payment_method", paymentMethod).increment();
    }

    public void orderStatusChanged(String status) {
        registry.counter("shopkart.orders.status.changes", "status", status).increment();
    }

    public void checkoutReplayed() {
        registry.counter("shopkart.checkout.replays").increment();
    }

    public void stockShortfall() {
        registry.counter("shopkart.stock.shortfalls").increment();
    }

    public void payment(String status) {
        registry.counter("shopkart.payments", "status", status).increment();
    }

    public void paymentRejected(String reason) {
        registry.counter("shopkart.payments.rejected", "reason", reason).increment();
    }

    public void login(boolean success) {
        registry.counter("shopkart.logins", "result", success ? "success" : "failure").increment();
    }

    public void accountLocked() {
        registry.counter("shopkart.account.lockouts").increment();
    }

    public void rateLimited(String group) {
        registry.counter("shopkart.rate.limited", "group", group).increment();
    }
}
