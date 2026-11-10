package backend.dto;

import backend.model.Order;
import backend.model.OrderStatus;
import backend.model.Shipment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A vendor's worklist row: one shipment of one order. */
public record VendorOrderSummaryResponse(
        UUID orderId,
        String orderNumber,
        UUID shipmentId,
        OrderStatus status,
        int itemCount,
        BigDecimal subtotal,
        String currency,
        Instant createdAt) {

    public static VendorOrderSummaryResponse from(Order o, Shipment s) {
        return new VendorOrderSummaryResponse(o.id(), o.orderNumber(), s.id(), s.status(),
                o.itemsOf(s).stream().mapToInt(i -> i.quantity()).sum(), s.subtotal(), o.currency(), o.createdAt());
    }
}
