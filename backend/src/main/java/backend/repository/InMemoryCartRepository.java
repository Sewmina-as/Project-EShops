package backend.repository;

import backend.model.Cart;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/** Temporary in-memory cart store (lost on restart). Replace with a database table. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryCartRepository implements CartRepository {

    private final Map<UUID, Cart> carts = new ConcurrentHashMap<>();

    @Override
    public Cart get(UUID userId) {
        return carts.getOrDefault(userId, Cart.empty(userId));
    }

    @Override
    public Cart update(UUID userId, UnaryOperator<Cart> change) {
        // compute() is atomic per key and leaves the map untouched if the function throws.
        return carts.compute(userId, (id, current) -> change.apply(current == null ? Cart.empty(id) : current));
    }
}
