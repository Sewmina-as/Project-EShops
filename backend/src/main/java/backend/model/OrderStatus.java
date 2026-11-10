package backend.model;

import java.util.Collection;
import java.util.List;

/**
 * Order life cycle.
 *
 * <pre>
 * PENDING_PAYMENT -> CONFIRMED -> PROCESSING -> SHIPPED -> DELIVERED
 *        |               |            |
 *        +---------------+------------+--> CANCELLED
 * </pre>
 * DELIVERED and CANCELLED are final. Cash-on-delivery orders start at CONFIRMED; online-payment
 * orders start at PENDING_PAYMENT and are cancelled automatically if not paid in time (Phase 5 adds
 * the payment callback that confirms them).
 */
public enum OrderStatus {
    PENDING_PAYMENT,
    CONFIRMED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    /** @return true if moving from this status to {@code next} is allowed */
    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case PENDING_PAYMENT -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == PROCESSING || next == CANCELLED;
            case PROCESSING -> next == SHIPPED || next == CANCELLED;
            case SHIPPED -> next == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    /** @return true if the customer may cancel an order in this status (later stages need an admin) */
    public boolean isCancellableByCustomer() {
        return this == PENDING_PAYMENT || this == CONFIRMED;
    }

    /**
     * Works out the order's overall status from its shipments' statuses (cancelled shipments are ignored
     * unless all are cancelled):
     * <ul>
     *   <li>all delivered: DELIVERED; all shipped or delivered: SHIPPED</li>
     *   <li>at least one shipment being prepared or further along: PROCESSING</li>
     *   <li>otherwise CONFIRMED, or PENDING_PAYMENT while still unpaid</li>
     * </ul>
     */
    public static OrderStatus derive(Collection<OrderStatus> shipmentStatuses) {
        List<OrderStatus> active = shipmentStatuses.stream().filter(s -> s != CANCELLED).toList();
        if (active.isEmpty()) {
            return CANCELLED;
        }
        int min = active.stream().mapToInt(Enum::ordinal).min().orElseThrow();
        int max = active.stream().mapToInt(Enum::ordinal).max().orElseThrow();
        if (min == DELIVERED.ordinal()) {
            return DELIVERED;
        }
        if (min >= SHIPPED.ordinal()) {
            return SHIPPED;
        }
        if (max >= PROCESSING.ordinal()) {
            return PROCESSING;
        }
        return min == PENDING_PAYMENT.ordinal() ? PENDING_PAYMENT : CONFIRMED;
    }
}
