package backend.dto;

import backend.model.Order;
import backend.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Compact order row for lists. */
public record OrderSummaryResponse(
        UUID id,
        String orderNumber,
        OrderStatus status,
        BigDecimal total,
        String currency,
        int itemCount,
        Instant createdAt) {

    public static OrderSummaryResponse from(Order o) {
        return new OrderSummaryResponse(o.id(), o.orderNumber(), o.status(), o.total(), o.currency(),
                o.itemCount(), o.createdAt());
    }
}
