package backend.store;

import backend.model.OrderStatus;
import backend.model.StoreStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static backend.model.OrderStatus.CANCELLED;
import static backend.model.OrderStatus.CONFIRMED;
import static backend.model.OrderStatus.DELIVERED;
import static backend.model.OrderStatus.PENDING_PAYMENT;
import static backend.model.OrderStatus.PROCESSING;
import static backend.model.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests of the rules that turn shipment statuses into an order status, and of the store life cycle. */
class OrderStatusDerivationTest {

    @Test
    void aSingleShipmentSimplyMirrorsItself() {
        for (OrderStatus status : OrderStatus.values()) {
            assertThat(OrderStatus.derive(List.of(status))).isEqualTo(status);
        }
    }

    @Test
    void unpaidAndFreshlyConfirmedOrdersStayAtThatStatus() {
        assertThat(OrderStatus.derive(List.of(PENDING_PAYMENT, PENDING_PAYMENT))).isEqualTo(PENDING_PAYMENT);
        assertThat(OrderStatus.derive(List.of(CONFIRMED, CONFIRMED, CONFIRMED))).isEqualTo(CONFIRMED);
    }

    @Test
    void anyProgressMeansProcessingUntilEveryShipmentHasShipped() {
        assertThat(OrderStatus.derive(List.of(PROCESSING, CONFIRMED))).isEqualTo(PROCESSING);
        assertThat(OrderStatus.derive(List.of(SHIPPED, CONFIRMED))).isEqualTo(PROCESSING);
        assertThat(OrderStatus.derive(List.of(DELIVERED, PROCESSING))).isEqualTo(PROCESSING);
        assertThat(OrderStatus.derive(List.of(SHIPPED, SHIPPED))).isEqualTo(SHIPPED);
        assertThat(OrderStatus.derive(List.of(SHIPPED, DELIVERED))).isEqualTo(SHIPPED);
        assertThat(OrderStatus.derive(List.of(DELIVERED, DELIVERED))).isEqualTo(DELIVERED);
    }

    @Test
    void cancelledShipmentsAreIgnoredUnlessEveryShipmentIsCancelled() {
        assertThat(OrderStatus.derive(List.of(CANCELLED, CONFIRMED))).isEqualTo(CONFIRMED);
        assertThat(OrderStatus.derive(List.of(CANCELLED, DELIVERED))).isEqualTo(DELIVERED);
        assertThat(OrderStatus.derive(List.of(CANCELLED, SHIPPED, SHIPPED))).isEqualTo(SHIPPED);
        assertThat(OrderStatus.derive(List.of(CANCELLED, CANCELLED))).isEqualTo(CANCELLED);
    }

    @Test
    void storeLifeCycleAllowsOnlyTheDocumentedMoves() {
        assertThat(StoreStatus.PENDING.canTransitionTo(StoreStatus.ACTIVE)).isTrue();
        assertThat(StoreStatus.PENDING.canTransitionTo(StoreStatus.REJECTED)).isTrue();
        assertThat(StoreStatus.PENDING.canTransitionTo(StoreStatus.SUSPENDED)).isFalse();
        assertThat(StoreStatus.ACTIVE.canTransitionTo(StoreStatus.SUSPENDED)).isTrue();
        assertThat(StoreStatus.ACTIVE.canTransitionTo(StoreStatus.REJECTED)).isFalse();
        assertThat(StoreStatus.SUSPENDED.canTransitionTo(StoreStatus.ACTIVE)).isTrue();
        assertThat(StoreStatus.REJECTED.canTransitionTo(StoreStatus.ACTIVE)).isTrue();
        assertThat(StoreStatus.REJECTED.canTransitionTo(StoreStatus.SUSPENDED)).isFalse();
    }
}
