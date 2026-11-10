package backend.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The part of an order that one seller ships. An order has one shipment per store (plus one for the
 * platform's own products). The customer pays once for the whole order; each seller moves only their own
 * shipment through PROCESSING, SHIPPED and DELIVERED, and the order's overall status is derived from its
 * shipments (see {@link OrderStatus#derive}).
 *
 * @param id             unique id
 * @param storeId        the selling store, or null for the platform itself
 * @param storeName      store name at order time ("ShopKart" for the platform)
 * @param status         this shipment's status (same life cycle as an order)
 * @param trackingNumber courier tracking reference set when shipping, may be null
 * @param subtotal       sum of this shipment's item totals (shipping is charged per order, not per shipment)
 * @param history        every status this shipment has been in
 */
public record Shipment(
        UUID id,
        UUID storeId,
        String storeName,
        OrderStatus status,
        String trackingNumber,
        BigDecimal subtotal,
        List<StatusChange> history) {

    public Shipment {
        history = List.copyOf(history);
    }

    /** @return true if the platform itself sells this shipment (no vendor store) */
    public boolean isPlatform() {
        return storeId == null;
    }

    /** @return a copy in the new status; {@code tracking} replaces the tracking number when not null */
    public Shipment withStatus(OrderStatus next, Instant at, String note, UUID changedBy, String tracking) {
        List<StatusChange> newHistory = new ArrayList<>(history);
        newHistory.add(new StatusChange(next, at, note, changedBy));
        return new Shipment(id, storeId, storeName, next, tracking != null ? tracking : trackingNumber, subtotal,
                newHistory);
    }
}
