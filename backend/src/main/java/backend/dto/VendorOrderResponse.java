package backend.dto;

import backend.model.Order;
import backend.model.OrderStatus;
import backend.model.Shipment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A vendor's view of one order: only their own shipment and items, plus what is needed to deliver
 * (name, phone, address, note). The customer's account id and email, other sellers' items, payment data
 * and the order totals are not included.
 */
public record VendorOrderResponse(
        UUID orderId,
        String orderNumber,
        Instant createdAt,
        UUID shipmentId,
        OrderStatus status,
        String trackingNumber,
        BigDecimal subtotal,
        String currency,
        List<OrderResponse.Item> items,
        OrderResponse.Address shippingAddress,
        String note,
        List<Entry> history) {

    /** Shipment history entry without the acting user. */
    public record Entry(OrderStatus status, Instant at, String note) {
    }

    public static VendorOrderResponse from(Order o, Shipment s) {
        var a = o.shippingAddress();
        return new VendorOrderResponse(o.id(), o.orderNumber(), o.createdAt(), s.id(), s.status(), s.trackingNumber(),
                s.subtotal(), o.currency(),
                o.itemsOf(s).stream().map(i -> new OrderResponse.Item(i.productId(), i.name(), i.imageUrl(),
                        i.unitPrice(), i.quantity(), i.lineTotal())).toList(),
                new OrderResponse.Address(a.fullName(), a.phone(), a.line1(), a.line2(), a.city(), a.district(),
                        a.postalCode(), a.country()),
                o.note(), s.history().stream().map(h -> new Entry(h.status(), h.at(), h.note())).toList());
    }
}
