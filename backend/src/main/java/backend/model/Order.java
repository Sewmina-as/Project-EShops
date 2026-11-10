package backend.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A placed order. Immutable: every change creates a new instance with a higher {@code version}, and the
 * repository only accepts it if the stored version is still the one the change was based on (optimistic
 * locking), so concurrent changes can never silently overwrite each other. Shipments live inside the order,
 * so a change by a vendor and a change by an administrator are protected by the same version check.
 *
 * @param id              unique id
 * @param orderNumber     short human-friendly reference such as SK-20261108-7KQ4ZB
 * @param userId          owner
 * @param status          overall status, derived from the shipments once the order is paid
 * @param paymentMethod   chosen payment method
 * @param items           purchased lines (price snapshots)
 * @param shipments       one per selling store (and one for the platform's own products)
 * @param shippingAddress delivery address snapshot
 * @param note            optional customer note
 * @param subtotal        sum of line totals
 * @param shippingFee     shipping charged (once per order)
 * @param total           subtotal + shipping; what the customer pays
 * @param currency        ISO-4217 code
 * @param history         every overall status the order has been in, oldest first
 * @param createdAt       placement time
 * @param updatedAt       last change time
 * @param version         optimistic-lock counter, starts at 0
 */
public record Order(
        UUID id,
        String orderNumber,
        UUID userId,
        OrderStatus status,
        PaymentMethod paymentMethod,
        List<OrderItem> items,
        List<Shipment> shipments,
        ShippingAddress shippingAddress,
        String note,
        BigDecimal subtotal,
        BigDecimal shippingFee,
        BigDecimal total,
        String currency,
        List<StatusChange> history,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public Order {
        items = List.copyOf(items);
        shipments = List.copyOf(shipments);
        history = List.copyOf(history);
    }

    /** @return total number of units across all lines */
    public int itemCount() {
        return items.stream().mapToInt(OrderItem::quantity).sum();
    }

    /** @return the shipment with this id, if the order has it */
    public Optional<Shipment> shipment(UUID shipmentId) {
        return shipments.stream().filter(s -> s.id().equals(shipmentId)).findFirst();
    }

    /** @return the items that belong to the given shipment */
    public List<OrderItem> itemsOf(Shipment shipment) {
        return items.stream().filter(i -> java.util.Objects.equals(i.storeId(), shipment.storeId())).toList();
    }

    /** @return true if one of the shipments belongs to the given store */
    public boolean hasShipmentFor(UUID storeId) {
        return shipments.stream().anyMatch(s -> storeId.equals(s.storeId()));
    }

    /**
     * @param newShipments  the shipments after the change
     * @param newStatus     the derived overall status
     * @param recordEntry   add a history entry even if the overall status did not change (e.g. refund notes)
     * @return a copy with the version incremented; an overall-history entry is added when the status changed or {@code recordEntry} is set
     */
    public Order withShipments(List<Shipment> newShipments, OrderStatus newStatus, Instant at, String changeNote,
                               UUID changedBy, boolean recordEntry) {
        List<StatusChange> newHistory = new ArrayList<>(history);
        if (newStatus != status || recordEntry) {
            newHistory.add(new StatusChange(newStatus, at, changeNote, changedBy));
        }
        return new Order(id, orderNumber, userId, newStatus, paymentMethod, items, newShipments, shippingAddress, note,
                subtotal, shippingFee, total, currency, newHistory, createdAt, at, version + 1);
    }
}
