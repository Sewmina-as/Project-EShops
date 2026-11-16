package backend.service;

import backend.model.Order;
import backend.observability.BusinessMetrics;
import backend.model.OrderStatus;
import backend.model.Shipment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Order events for the dedicated {@code AUDIT} logger (same stream as security events). Logs ids,
 * statuses and totals only, never addresses or phone numbers.
 */
@Component
public class OrderAuditLogger {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    private final BusinessMetrics metrics;

    public OrderAuditLogger(BusinessMetrics metrics) {
        this.metrics = metrics;
    }

    public void placed(Order o) {
        metrics.orderPlaced(o.paymentMethod().name());
        audit.info("event=ORDER_PLACED orderId={} orderNumber={} userId={} status={} total={} {} items={} shipments={}",
                o.id(), o.orderNumber(), o.userId(), o.status(), o.total(), o.currency(), o.itemCount(),
                o.shipments().size());
    }

    public void replayed(UUID userId, UUID orderId) {
        metrics.checkoutReplayed();
        audit.info("event=ORDER_IDEMPOTENT_REPLAY orderId={} userId={}", orderId, userId);
    }

    public void stockShortfall(UUID userId, int products) {
        metrics.stockShortfall();
        audit.warn("event=ORDER_STOCK_SHORTFALL userId={} products={}", userId, products);
    }

    public void statusChanged(Order o, OrderStatus from, UUID actor) {
        metrics.orderStatusChanged(o.status().name());
        audit.info("event=ORDER_STATUS_CHANGED orderId={} from={} to={} actor={}",
                o.id(), from, o.status(), actor == null ? "system" : actor);
    }

    public void shipmentChanged(Order o, Shipment s, OrderStatus from, UUID actor) {
        audit.info("event=SHIPMENT_STATUS_CHANGED orderId={} shipmentId={} storeId={} from={} to={} orderStatus={} actor={}",
                o.id(), s.id(), s.storeId(), from, s.status(), o.status(), actor == null ? "system" : actor);
    }

    public void partialRefundRequired(Order o, Shipment s) {
        audit.warn("event=SHIPMENT_CANCELLED_PAID orderId={} shipmentId={} amount={} {} action=partial_refund_required",
                o.id(), s.id(), s.subtotal(), o.currency());
    }
}
