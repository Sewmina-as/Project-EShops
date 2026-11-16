package backend.repository;

import backend.model.Order;
import backend.model.OrderStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Temporary in-memory order store (lost on restart). Replace with database tables. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryOrderRepository implements OrderRepository {

    private static final Comparator<Order> NEWEST_FIRST =
            Comparator.comparing(Order::createdAt).thenComparing(Order::id).reversed();

    private final Map<UUID, Order> orders = new ConcurrentHashMap<>();

    @Override
    public void insert(Order order) {
        orders.put(order.id(), order);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public Optional<Order> findByOrderNumber(String orderNumber) {
        return orders.values().stream().filter(o -> o.orderNumber().equals(orderNumber)).findFirst();
    }

    @Override
    public boolean existsDeliveredPurchase(UUID userId, Long productId) {
        return orders.values().stream()
                .filter(o -> o.userId().equals(userId) && o.status() == OrderStatus.DELIVERED)
                .anyMatch(o -> o.items().stream().anyMatch(i -> i.productId().equals(productId)));
    }

    @Override
    public PageResult<Order> findByUser(UUID userId, int page, int size) {
        return PageResult.slice(orders.values().stream()
                .filter(o -> o.userId().equals(userId)).sorted(NEWEST_FIRST).toList(), page, size);
    }

    @Override
    public PageResult<Order> findByStore(UUID storeId, OrderStatus shipmentStatus, int page, int size) {
        return PageResult.slice(orders.values().stream()
                .filter(o -> o.shipments().stream().anyMatch(s -> storeId.equals(s.storeId())
                        && (shipmentStatus == null || s.status() == shipmentStatus)))
                .sorted(NEWEST_FIRST).toList(), page, size);
    }

    @Override
    public PageResult<Order> search(OrderStatus status, int page, int size) {
        return PageResult.slice(orders.values().stream()
                .filter(o -> status == null || o.status() == status).sorted(NEWEST_FIRST).toList(), page, size);
    }

    @Override
    public List<Order> findPendingPaymentCreatedBefore(Instant cutoff) {
        return orders.values().stream()
                .filter(o -> o.status() == OrderStatus.PENDING_PAYMENT && o.createdAt().isBefore(cutoff)).toList();
    }

    @Override
    public boolean replaceIfVersion(Order updated, long expectedVersion) {
        boolean[] replaced = {false};
        orders.computeIfPresent(updated.id(), (id, current) -> {
            if (current.version() == expectedVersion) {
                replaced[0] = true;
                return updated;
            }
            return current;
        });
        return replaced[0];
    }
}
