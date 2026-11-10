package backend.service;

import backend.dto.PageResponse;
import backend.dto.ShipmentStatusRequest;
import backend.dto.VendorOrderResponse;
import backend.dto.VendorOrderSummaryResponse;
import backend.exception.ResourceNotFoundException;
import backend.model.Order;
import backend.model.OrderStatus;
import backend.model.Shipment;
import backend.model.Store;
import backend.repository.OrderRepository;
import backend.repository.PageResult;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * A vendor's order work: see the shipments that include their store and move them forward.
 * Vendors only ever see their own items and the delivery details needed to ship, never the customer's account,
 * other sellers' items, payment data or order totals.
 */
@Service
public class VendorOrderService {

    private final StoreService stores;
    private final OrderRepository orders;
    private final OrderService orderService;

    public VendorOrderService(StoreService stores, OrderRepository orders, OrderService orderService) {
        this.stores = stores;
        this.orders = orders;
        this.orderService = orderService;
    }

    /** The vendor's shipments, newest order first, optionally filtered by the shipment's status. */
    public PageResponse<VendorOrderSummaryResponse> list(UUID userId, OrderStatus status, int page, int size) {
        Store store = stores.requireActiveStoreOf(userId);
        PageResult<Order> result = orders.findByStore(store.id(), status, page, size);
        return PageResponse.of(result.items().stream()
                .map(o -> VendorOrderSummaryResponse.from(o, shipmentOf(o, store))).toList(), page, size,
                result.totalItems());
    }

    /** @throws ResourceNotFoundException if the order has no shipment of this vendor's store */
    public VendorOrderResponse get(UUID userId, UUID orderId) {
        Store store = stores.requireActiveStoreOf(userId);
        Order order = orders.findById(orderId).filter(o -> o.hasShipmentFor(store.id()))
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        return VendorOrderResponse.from(order, shipmentOf(order, store));
    }

    /** Moves the vendor's own shipment (PROCESSING, SHIPPED, DELIVERED or CANCELLED). */
    public VendorOrderResponse changeStatus(UUID userId, UUID orderId, UUID shipmentId, ShipmentStatusRequest request) {
        Store store = stores.requireActiveStoreOf(userId);
        Order updated = orderService.changeShipmentStatus(orderId, shipmentId, request.status(), request.note(),
                request.trackingNumber(), userId, store.id());
        return VendorOrderResponse.from(updated, updated.shipment(shipmentId).orElseThrow());
    }

    private static Shipment shipmentOf(Order order, Store store) {
        return order.shipments().stream().filter(s -> store.id().equals(s.storeId())).findFirst().orElseThrow();
    }
}
