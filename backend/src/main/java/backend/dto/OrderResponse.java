package backend.dto;

import backend.model.Order;
import backend.model.OrderStatus;
import backend.model.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Full order detail including shipments and the status history. The customer pays once for the whole
 * order; each shipment is fulfilled and tracked separately by its seller.
 */
public record OrderResponse(
        UUID id,
        String orderNumber,
        UUID customerId,
        OrderStatus status,
        PaymentMethod paymentMethod,
        List<Item> items,
        List<ShipmentView> shipments,
        Address shippingAddress,
        String note,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal total,
        String currency,
        List<StatusEntry> history,
        Instant createdAt,
        Instant updatedAt) {

    /** A purchased line (price as charged at order time). */
    public record Item(Long productId, String name, String imageUrl, BigDecimal unitPrice, int quantity,
                       BigDecimal lineTotal) {
    }

    /** One seller's part of the order. */
    public record ShipmentView(UUID id, String soldBy, OrderStatus status, String trackingNumber, BigDecimal subtotal,
                               List<Item> items, List<StatusEntry> history) {
    }

    /** The delivery address of the order. */
    public record Address(String fullName, String phone, String line1, String line2, String city, String district,
                          String postalCode, String country) {
    }

    /** One step of a history; {@code changedBy} is null for system actions. */
    public record StatusEntry(OrderStatus status, Instant at, String note, UUID changedBy) {
    }

    private static Item item(backend.model.OrderItem i) {
        return new Item(i.productId(), i.name(), i.imageUrl(), i.unitPrice(), i.quantity(), i.lineTotal());
    }

    private static List<StatusEntry> entries(List<backend.model.StatusChange> history) {
        return history.stream().map(h -> new StatusEntry(h.status(), h.at(), h.note(), h.changedBy())).toList();
    }

    public static OrderResponse from(Order o) {
        var a = o.shippingAddress();
        return new OrderResponse(o.id(), o.orderNumber(), o.userId(), o.status(), o.paymentMethod(),
                o.items().stream().map(OrderResponse::item).toList(),
                o.shipments().stream().map(s -> new ShipmentView(s.id(), s.storeName(), s.status(),
                        s.trackingNumber(), s.subtotal(), o.itemsOf(s).stream().map(OrderResponse::item).toList(),
                        entries(s.history()))).toList(),
                new Address(a.fullName(), a.phone(), a.line1(), a.line2(), a.city(), a.district(), a.postalCode(),
                        a.country()),
                o.note(), o.subtotal(), o.shippingFee(), o.total(), o.currency(), entries(o.history()),
                o.createdAt(), o.updatedAt());
    }
}
