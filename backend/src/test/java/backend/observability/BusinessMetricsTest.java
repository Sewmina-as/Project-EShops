package backend.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests of the business counters (names and tags are what dashboards and alerts depend on). */
class BusinessMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final BusinessMetrics metrics = new BusinessMetrics(registry);

    @Test
    void ordersAndPaymentsAreCountedByLowCardinalityTags() {
        metrics.orderPlaced("ONLINE");
        metrics.orderPlaced("ONLINE");
        metrics.orderPlaced("CASH_ON_DELIVERY");
        metrics.payment("SUCCESS");
        metrics.paymentRejected("signature");
        metrics.orderStatusChanged("CANCELLED");

        assertThat(registry.counter("shopkart.orders.placed", "payment_method", "ONLINE").count()).isEqualTo(2);
        assertThat(registry.counter("shopkart.orders.placed", "payment_method", "CASH_ON_DELIVERY").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.payments", "status", "SUCCESS").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.payments.rejected", "reason", "signature").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.orders.status.changes", "status", "CANCELLED").count()).isEqualTo(1);
    }

    @Test
    void securityEventsAreCounted() {
        metrics.login(true);
        metrics.login(false);
        metrics.login(false);
        metrics.accountLocked();
        metrics.rateLimited("auth");
        metrics.stockShortfall();
        metrics.checkoutReplayed();

        assertThat(registry.counter("shopkart.logins", "result", "success").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.logins", "result", "failure").count()).isEqualTo(2);
        assertThat(registry.counter("shopkart.account.lockouts").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.rate.limited", "group", "auth").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.stock.shortfalls").count()).isEqualTo(1);
        assertThat(registry.counter("shopkart.checkout.replays").count()).isEqualTo(1);
    }
}
