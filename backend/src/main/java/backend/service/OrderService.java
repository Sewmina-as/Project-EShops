package backend.service;

import backend.dto.OrderResponse;
import backend.dto.OrderSummaryResponse;
import backend.dto.PageResponse;
import backend.dto.PlaceOrderRequest;
import backend.exception.BadRequestException;
import backend.exception.ConflictException;
import backend.exception.ResourceNotFoundException;
import backend.model.Cart;
import backend.model.CartLine;
import backend.model.Order;
import backend.model.OrderItem;
import backend.model.OrderStatus;
import backend.model.PaymentMethod;
import backend.model.Product;
import backend.model.Shipment;
import backend.model.StatusChange;
import backend.model.Store;
import backend.model.StoreStatus;
import backend.repository.CartRepository;
import backend.repository.IdempotencyStore;
import backend.repository.OrderRepository;
import backend.repository.PageResult;
import backend.repository.ProductRepository;
import backend.repository.StockShortfall;
import backend.repository.StoreRepository;
import backend.util.TextSanitizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Checkout and order management.
 *
 * <h2>Consistency model (transaction management)</h2>
 * Checkout touches several stores (stock, cart, orders, idempotency). Until a real database provides
 * transactions, consistency is kept by:
 * <ul>
 *   <li><b>All-or-nothing stock reservation</b> ({@link ProductRepository#reserveStock}): never oversells,
 *       even when two customers buy the last unit at the same moment.</li>
 *   <li><b>Compensation</b>: if anything fails after stock was reserved, the stock is released again.</li>
 *   <li><b>Idempotency keys</b>: a retried checkout returns the original order and never double-charges stock.</li>
 *   <li><b>Optimistic locking</b> on orders: concurrent status changes cannot overwrite each other;
 *       the loser gets a 409 and may retry.</li>
 *   <li><b>Release exactly once</b>: stock is returned only by the request that won the status change to CANCELLED.</li>
 * </ul>
 * With PostgreSQL the same flow becomes a single {@code @Transactional} method (see ADR-023).
 *
 * <h2>Shipments (order splitting)</h2>
 * Checkout creates <b>one order and one payment</b> with one {@link Shipment} per seller. Order-level actions
 * (payment confirmation, customer cancellation, admin status changes) apply to all shipments; sellers move only
 * their own shipment. The order's status is always derived from its shipments ({@link OrderStatus#derive}).
 */
@Service
public class OrderService {

    /** Result of placing an order; {@code replay} is true when an earlier identical request is being answered again. */
    public record PlacedOrder(OrderResponse order, boolean replay) {
    }

    /** What happened when a successful payment was applied to an order. */
    public enum PaymentOutcome {
        /** The order moved from PENDING_PAYMENT to CONFIRMED. */
        CONFIRMED,
        /** The order was already confirmed (or further along): duplicate notification. */
        ALREADY_CONFIRMED,
        /** The order had been cancelled (e.g. expired) before the money arrived: a refund is needed. */
        ORDER_CANCELLED
    }

    private static final String ORDER_NUMBER_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final OrderRepository orders;
    private final CartRepository carts;
    private final ProductRepository products;
    private final StoreRepository stores;
    private final IdempotencyStore idempotency;
    private final PricingService pricing;
    private final OrderAuditLogger audit;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    public OrderService(OrderRepository orders, CartRepository carts, ProductRepository products,
                        StoreRepository stores, IdempotencyStore idempotency, PricingService pricing,
                        OrderAuditLogger audit, Clock clock, PlatformTransactionManager transactionManager) {
        this.orders = orders;
        this.carts = carts;
        this.products = products;
        this.stores = stores;
        this.idempotency = idempotency;
        this.pricing = pricing;
        this.audit = audit;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ customer

    /**
     * Turns the user's cart into an order.
     *
     * @param idempotencyKey client-generated unique key for this checkout attempt (reuse it when retrying)
     * @throws BadRequestException if the cart is empty
     * @throws ConflictException   if stock ran out, the key is reused for a different request or is still running
     */
    public PlacedOrder placeOrder(UUID userId, String idempotencyKey, PlaceOrderRequest request) {
        Instant now = clock.instant();
        IdempotencyStore.Result idem = idempotency.begin(userId, idempotencyKey, requestHash(request), now);
        switch (idem.outcome()) {
            case REPLAY -> {
                audit.replayed(userId, idem.orderId());
                return new PlacedOrder(OrderResponse.from(findOwned(userId, idem.orderId())), true);
            }
            case MISMATCH -> throw new ConflictException(
                    "This Idempotency-Key was already used with a different request.");
            case IN_PROGRESS -> throw new ConflictException(
                    "A request with this Idempotency-Key is still being processed.");
            case STARTED -> { /* we own the key: continue */ }
        }

        try {
            // One transaction (PostgreSQL): stock reservation, order, cart clean-up and the idempotency record are
            // committed together or not at all. In memory mode this is a no-op and the compensation logic applies.
            Order order = tx.execute(status -> {
                Order created = createOrder(userId, request, now);
                idempotency.complete(userId, idempotencyKey, created.id());
                return created;
            });
            return new PlacedOrder(OrderResponse.from(order), false);
        } catch (RuntimeException e) {
            idempotency.abort(userId, idempotencyKey); // let the client retry after fixing the problem
            throw e;
        }
    }

    public PageResponse<OrderSummaryResponse> listMine(UUID userId, int page, int size) {
        PageResult<Order> result = orders.findByUser(userId, page, size);
        return PageResponse.of(result.items().stream().map(OrderSummaryResponse::from).toList(), page, size,
                result.totalItems());
    }

    /** @throws ResourceNotFoundException if the order does not exist <em>or belongs to someone else</em> */
    public OrderResponse getMine(UUID userId, UUID orderId) {
        return OrderResponse.from(findOwned(userId, orderId));
    }

    /** Customer cancellation (only while PENDING_PAYMENT or CONFIRMED); stock is released. */
    public OrderResponse cancelMine(UUID userId, UUID orderId) {
        Order current = findOwned(userId, orderId);
        if (!current.status().isCancellableByCustomer()) {
            throw new ConflictException("This order can no longer be cancelled online. Please contact support.");
        }
        return OrderResponse.from(transition(current, OrderStatus.CANCELLED, "Cancelled by customer", userId));
    }

    // ------------------------------------------------------------------ admin

    public PageResponse<OrderSummaryResponse> listAll(OrderStatus status, int page, int size) {
        PageResult<Order> result = orders.search(status, page, size);
        return PageResponse.of(result.items().stream().map(OrderSummaryResponse::from).toList(), page, size,
                result.totalItems());
    }

    public OrderResponse getAny(UUID orderId) {
        return OrderResponse.from(orders.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId)));
    }

    /** Admin status change following the allowed transitions. Moving to CANCELLED releases the stock. */
    public OrderResponse changeStatus(UUID orderId, OrderStatus next, String note, UUID adminId) {
        Order current = orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        return OrderResponse.from(transition(current, next, note, adminId));
    }

    // ------------------------------------------------------------------ system

    /**
     * Applies a successful payment: PENDING_PAYMENT becomes CONFIRMED. Safe to call repeatedly and
     * concurrently (duplicate gateway notifications). If the order was cancelled in the meantime the
     * caller must flag the payment for refund.
     *
     * @param reference gateway payment id, recorded in the order history
     */
    public PaymentOutcome confirmPayment(UUID orderId, String reference) {
        Order current = orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        if (current.status() == OrderStatus.CANCELLED) {
            return PaymentOutcome.ORDER_CANCELLED;
        }
        if (current.status() != OrderStatus.PENDING_PAYMENT) {
            return PaymentOutcome.ALREADY_CONFIRMED;
        }
        try {
            transition(current, OrderStatus.CONFIRMED, "Payment received (" + reference + ")", null);
            return PaymentOutcome.CONFIRMED;
        } catch (ConflictException e) {
            // Someone else changed the order first: look at what it is now.
            Order latest = orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
            return latest.status() == OrderStatus.CANCELLED ? PaymentOutcome.ORDER_CANCELLED
                    : PaymentOutcome.ALREADY_CONFIRMED;
        }
    }

    /**
     * Cancels PENDING_PAYMENT orders created before {@code cutoff} and releases their stock.
     * Called by the scheduler; takes the cutoff as a parameter so it can be tested without waiting.
     *
     * @return number of orders cancelled
     */
    public int expireUnpaid(Instant cutoff) {
        int cancelled = 0;
        for (Order order : orders.findPendingPaymentCreatedBefore(cutoff)) {
            try {
                transition(order, OrderStatus.CANCELLED, "Payment not received in time", null);
                cancelled++;
            } catch (ConflictException ignored) {
                // Paid or cancelled by someone else in the meantime: leave it alone.
            }
        }
        return cancelled;
    }

    // ------------------------------------------------------------------ internals

    private Order createOrder(UUID userId, PlaceOrderRequest request, Instant now) {
        Cart cart = carts.get(userId);
        if (cart.isEmpty()) {
            throw new BadRequestException("Your cart is empty.");
        }

        // Resolve products and build the quantity map in id order (stable lock order for SQL later).
        Map<Long, Product> byId = new HashMap<>();
        Map<Long, Integer> quantities = new TreeMap<>();
        for (CartLine line : cart.lines()) {
            Product p = products.findById(line.productId()).filter(Product::active).filter(this::sellerIsActive)
                    .orElseThrow(() -> new ConflictException(
                            "An item in your cart is no longer available. Please review your cart."));
            byId.put(p.id(), p);
            quantities.merge(p.id(), line.quantity(), Integer::sum);
        }

        List<StockShortfall> shortfalls = products.reserveStock(quantities);
        if (!shortfalls.isEmpty()) {
            audit.stockShortfall(userId, shortfalls.size());
            throw new ConflictException("Not enough stock for: " + shortfalls.stream()
                    .map(s -> byId.get(s.productId()).name() + " (requested " + s.requested() + ", available "
                            + s.available() + ")")
                    .collect(Collectors.joining(", ")) + ". Please update your cart.");
        }

        try {
            OrderStatus initial = request.paymentMethod() == PaymentMethod.CASH_ON_DELIVERY
                    ? OrderStatus.CONFIRMED : OrderStatus.PENDING_PAYMENT;

            // One shipment per seller (null key = the platform's own products), keeping item order.
            List<OrderItem> items = new ArrayList<>();
            Map<UUID, List<OrderItem>> bySeller = new LinkedHashMap<>();
            BigDecimal subtotal = BigDecimal.ZERO;
            for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
                Product p = byId.get(e.getKey());
                BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(e.getValue()));
                OrderItem item = new OrderItem(p.id(), p.name(), p.imageUrl(), p.price(), e.getValue(), lineTotal,
                        p.storeId());
                items.add(item);
                bySeller.computeIfAbsent(p.storeId(), k -> new ArrayList<>()).add(item);
                subtotal = subtotal.add(lineTotal);
            }
            List<Shipment> shipments = new ArrayList<>();
            for (Map.Entry<UUID, List<OrderItem>> seller : bySeller.entrySet()) {
                BigDecimal shipmentSubtotal = seller.getValue().stream().map(OrderItem::lineTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                shipments.add(new Shipment(UUID.randomUUID(), seller.getKey(), sellerName(seller.getKey()), initial,
                        null, shipmentSubtotal, List.of(new StatusChange(initial, now, "Order placed", userId))));
            }
            PricingService.Totals totals = pricing.price(subtotal);

            Order order = new Order(UUID.randomUUID(), newOrderNumber(now), userId, initial, request.paymentMethod(),
                    items, shipments, request.shippingAddress().toModel(), blankToNull(request.note()),
                    totals.subtotal(), totals.shippingFee(), totals.total(), pricing.currency(),
                    List.of(new StatusChange(initial, now, "Order placed", userId)), now, now, 0);
            orders.insert(order);

            // Remove only what was bought; anything added to the cart meanwhile stays.
            carts.update(userId, c -> {
                Cart result = c;
                for (Long productId : quantities.keySet()) {
                    result = result.without(productId, now);
                }
                return result;
            });
            audit.placed(order);
            return order;
        } catch (RuntimeException e) {
            products.releaseStock(quantities); // compensate: never leave stock reserved for a failed order
            throw e;
        }
    }

    /**
     * Order-level status change (customer cancellation, admin action, payment confirmation, expiry).
     * The change is applied to every shipment that can make the move; the order's own status is then derived.
     * Uses optimistic locking and releases the stock of shipments that became cancelled.
     */
    private Order transition(Order current, OrderStatus next, String note, UUID actor) {
        if (!current.status().canTransitionTo(next)) {
            throw new ConflictException("An order cannot move from " + current.status() + " to " + next + ".");
        }
        if (next == OrderStatus.CANCELLED && current.shipments().stream()
                .anyMatch(s -> s.status() == OrderStatus.SHIPPED || s.status() == OrderStatus.DELIVERED)) {
            throw new ConflictException(
                    "Some shipments have already been shipped. Cancel the remaining shipments individually.");
        }

        Instant now = clock.instant();
        String cleanNote = blankToNull(note);
        List<Shipment> updated = new ArrayList<>();
        List<Shipment> cancelledNow = new ArrayList<>();
        boolean changed = false;
        for (Shipment shipment : current.shipments()) {
            if (shipment.status() != OrderStatus.CANCELLED && shipment.status().canTransitionTo(next)) {
                updated.add(shipment.withStatus(next, now, cleanNote, actor, null));
                changed = true;
                if (next == OrderStatus.CANCELLED) {
                    cancelledNow.add(shipment);
                }
            } else {
                updated.add(shipment);
            }
        }
        if (!changed) {
            throw new ConflictException("An order cannot move from " + current.status() + " to " + next + ".");
        }

        OrderStatus derived = OrderStatus.derive(updated.stream().map(Shipment::status).toList());
        Order updatedOrder = current.withShipments(updated, derived, now, cleanNote, actor, false);
        // The version check and the stock release are one unit: only the winner of the check releases stock, and a
        // failure after it rolls the status change back too (PostgreSQL).
        tx.executeWithoutResult(status -> {
            if (!orders.replaceIfVersion(updatedOrder, current.version())) {
                throw new ConflictException("The order was changed by another request. Please reload and retry.");
            }
            for (Shipment cancelled : cancelledNow) {
                products.releaseStock(quantitiesOf(current, i -> Objects.equals(i.storeId(), cancelled.storeId())));
            }
        });
        audit.statusChanged(updatedOrder, current.status(), actor);
        return updatedOrder;
    }

    /**
     * Moves one shipment (by its seller or by an administrator). The order's overall status follows.
     *
     * @param vendorStoreId the acting seller's store, or null for an administrator (who may move any shipment)
     * @return the updated order (domain object; callers map it to the view their audience may see)
     * @throws ResourceNotFoundException if the order or shipment does not exist, or the shipment is not the seller's
     * @throws ConflictException         if the shipment cannot make that move, or the order changed concurrently
     */
    public Order changeShipmentStatus(UUID orderId, UUID shipmentId, OrderStatus next, String note,
                                      String trackingNumber, UUID actorId, UUID vendorStoreId) {
        Order current = orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        Shipment shipment = current.shipment(shipmentId)
                .filter(s -> vendorStoreId == null || vendorStoreId.equals(s.storeId()))
                .orElseThrow(() -> new ResourceNotFoundException("Shipment", shipmentId));
        if (next == OrderStatus.PENDING_PAYMENT || next == OrderStatus.CONFIRMED) {
            throw new BadRequestException(
                    "A shipment can only be moved to PROCESSING, SHIPPED, DELIVERED or CANCELLED.");
        }
        if (!shipment.status().canTransitionTo(next)) {
            throw new ConflictException("A shipment cannot move from " + shipment.status() + " to " + next + ".");
        }

        Instant now = clock.instant();
        Shipment moved = shipment.withStatus(next, now, blankToNull(note), actorId,
                TextSanitizer.clean(trackingNumber));
        List<Shipment> updated = current.shipments().stream().map(s -> s.id().equals(shipmentId) ? moved : s).toList();
        OrderStatus derived = OrderStatus.derive(updated.stream().map(Shipment::status).toList());

        boolean refundDue = next == OrderStatus.CANCELLED && current.paymentMethod() == PaymentMethod.ONLINE
                && shipment.status() != OrderStatus.PENDING_PAYMENT;
        String orderNote = "Shipment of " + shipment.storeName() + ": " + next
                + (refundDue ? ". Partial refund of " + shipment.subtotal() + " " + current.currency() + " required."
                : "");
        Order updatedOrder = current.withShipments(updated, derived, now, orderNote, actorId, refundDue);
        tx.executeWithoutResult(status -> {
            if (!orders.replaceIfVersion(updatedOrder, current.version())) {
                throw new ConflictException("The order was changed by another request. Please reload and retry.");
            }
            if (next == OrderStatus.CANCELLED) {
                products.releaseStock(quantitiesOf(current, i -> Objects.equals(i.storeId(), shipment.storeId())));
            }
        });
        audit.shipmentChanged(updatedOrder, moved, shipment.status(), actorId);
        if (refundDue) {
            audit.partialRefundRequired(updatedOrder, moved);
        }
        if (derived != current.status()) {
            audit.statusChanged(updatedOrder, current.status(), actorId);
        }
        return updatedOrder;
    }

    /** Administrator convenience: {@link #changeShipmentStatus} on any shipment, returning the full order view. */
    public OrderResponse changeShipmentStatusAsAdmin(UUID orderId, UUID shipmentId, OrderStatus next, String note,
                                                     String trackingNumber, UUID adminId) {
        return OrderResponse.from(changeShipmentStatus(orderId, shipmentId, next, note, trackingNumber, adminId, null));
    }

    /** @return true if the product's seller is the platform or an ACTIVE store */
    private boolean sellerIsActive(Product p) {
        return p.storeId() == null
                || stores.findById(p.storeId()).map(s -> s.status() == StoreStatus.ACTIVE).orElse(false);
    }

    private String sellerName(UUID storeId) {
        return storeId == null ? ProductService.PLATFORM_SELLER
                : stores.findById(storeId).map(Store::name).orElse("Unknown store");
    }

    private Order findOwned(UUID userId, UUID orderId) {
        // Someone else's order looks exactly like a missing one, so ids cannot be probed.
        return orders.findById(orderId).filter(o -> o.userId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
    }

    private static Map<Long, Integer> quantitiesOf(Order order, Predicate<OrderItem> filter) {
        Map<Long, Integer> quantities = new TreeMap<>();
        order.items().stream().filter(filter).forEach(i -> quantities.merge(i.productId(), i.quantity(), Integer::sum));
        return quantities;
    }

    private String newOrderNumber(Instant now) {
        StringBuilder suffix = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            suffix.append(ORDER_NUMBER_ALPHABET.charAt(random.nextInt(ORDER_NUMBER_ALPHABET.length())));
        }
        return "SK-" + DAY.format(now) + "-" + suffix;
    }

    /** Hash of everything the client controls in the request, used to detect key reuse with a different payload. */
    private static String requestHash(PlaceOrderRequest r) {
        var a = r.shippingAddress().toModel();
        String canonical = String.join("\u0001", a.fullName(), a.phone(), a.line1(), nn(a.line2()), a.city(),
                nn(a.district()), nn(a.postalCode()), a.country(), String.valueOf(r.paymentMethod()),
                nn(blankToNull(r.note())));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static String nn(String s) {
        return s == null ? "" : s;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
