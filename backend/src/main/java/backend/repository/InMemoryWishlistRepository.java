package backend.repository;

import backend.model.WishlistItem;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Temporary in-memory wishlist store (lost on restart). */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryWishlistRepository implements WishlistRepository {

    private final Map<UUID, LinkedHashMap<Long, Instant>> lists = new ConcurrentHashMap<>();

    @Override
    public List<WishlistItem> list(UUID userId) {
        LinkedHashMap<Long, Instant> items = lists.get(userId);
        if (items == null) {
            return List.of();
        }
        List<WishlistItem> result = new ArrayList<>();
        synchronized (items) {
            items.forEach((productId, addedAt) -> result.add(new WishlistItem(productId, addedAt)));
        }
        Collections.reverse(result); // newest first
        return result;
    }

    @Override
    public AddResult add(UUID userId, Long productId, Instant now, int maxItems) {
        LinkedHashMap<Long, Instant> items = lists.computeIfAbsent(userId, id -> new LinkedHashMap<>());
        synchronized (items) {
            if (items.containsKey(productId)) {
                return AddResult.ALREADY_PRESENT;
            }
            if (items.size() >= maxItems) {
                return AddResult.FULL;
            }
            items.put(productId, now);
            return AddResult.ADDED;
        }
    }

    @Override
    public void remove(UUID userId, Long productId) {
        LinkedHashMap<Long, Instant> items = lists.get(userId);
        if (items != null) {
            synchronized (items) {
                items.remove(productId);
            }
        }
    }
}
