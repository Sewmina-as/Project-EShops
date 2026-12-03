package backend.repository;

import backend.model.Order;
import backend.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Storage abstraction for orders, including optimistic-locking updates. */
public interface OrderRepository {

    void insert(Order order);

    Optional<Order> findById(UUID id);

    /** Looks an order up by its public reference (used by payment notifications). */
    Optional<Order> findByOrderNumber(String orderNumber);

    /** Read inside a payment transaction. JDBC locks the parent even when no payment attempt exists yet. */
    default Optional<Order> findByIdForPayment(UUID id) {
        return findById(id);
    }

    default Optional<Order> findByNumberForPayment(String number) {
        return findByOrderNumber(number);
    }

    /** @return true if the user has a DELIVERED order containing the product (verified purchase) */
    boolean existsDeliveredPurchase(UUID userId, Long productId);

    /** A user's orders, newest first. */
    PageResult<Order> findByUser(UUID userId, int page, int size);

    /**
     * Orders that contain a shipment of the store, newest first, optionally restricted to the shipment's status
     * (a vendor's worklist).
     */
    PageResult<Order> findByStore(UUID storeId, OrderStatus shipmentStatus, int page, int size);

    /** All orders (admin), newest first, optionally restricted to one status. */
    PageResult<Order> search(OrderStatus status, int page, int size);

    /** PENDING_PAYMENT orders created before the cutoff (candidates for automatic cancellation). */
    List<Order> findPendingPaymentCreatedBefore(Instant cutoff);

    /**
     * Optimistic-lock update: stores {@code updated} only if the stored order still has
     * {@code expectedVersion}. SQL equivalent: {@code UPDATE ... WHERE id = ? AND version = ?}.
     *
     * @return false if the order was changed (or removed) in the meantime
     */
    boolean replaceIfVersion(Order updated, long expectedVersion);
}
