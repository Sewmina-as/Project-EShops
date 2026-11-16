package backend.repository;

import backend.model.Review;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Temporary in-memory review store. All mutations are synchronized to keep the uniqueness index consistent. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryReviewRepository implements ReviewRepository {

    private static final Comparator<Review> NEWEST = Comparator.comparing(Review::createdAt)
            .thenComparing(Review::id).reversed();

    private final Map<UUID, Review> byId = new HashMap<>();
    private final Map<String, UUID> idByUserAndProduct = new HashMap<>();

    private static String uniqueKey(Review r) {
        return r.userId() + ":" + r.productId();
    }

    @Override
    public synchronized Optional<Review> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public synchronized PageResult<Review> findByProduct(Long productId, ReviewSort sort, int page, int size) {
        Comparator<Review> order = switch (sort == null ? ReviewSort.NEWEST : sort) {
            case NEWEST -> NEWEST;
            case RATING_DESC -> Comparator.comparingInt(Review::rating).reversed().thenComparing(NEWEST);
            case RATING_ASC -> Comparator.comparingInt(Review::rating).thenComparing(NEWEST);
        };
        return PageResult.slice(byId.values().stream().filter(r -> r.productId().equals(productId)).sorted(order)
                .toList(), page, size);
    }

    @Override
    public synchronized PageResult<Review> findByUser(UUID userId, int page, int size) {
        return PageResult.slice(byId.values().stream().filter(r -> r.userId().equals(userId)).sorted(NEWEST)
                .toList(), page, size);
    }

    @Override
    public synchronized boolean insertIfAbsent(Review review) {
        if (idByUserAndProduct.containsKey(uniqueKey(review))) {
            return false;
        }
        idByUserAndProduct.put(uniqueKey(review), review.id());
        byId.put(review.id(), review);
        return true;
    }

    @Override
    public synchronized boolean replaceIfUnchanged(Review expected, Review updated) {
        if (!expected.equals(byId.get(expected.id()))) {
            return false;
        }
        byId.put(updated.id(), updated);
        return true;
    }

    @Override
    public synchronized Optional<Review> deleteById(UUID id) {
        Review removed = byId.remove(id);
        if (removed != null) {
            idByUserAndProduct.remove(uniqueKey(removed));
        }
        return Optional.ofNullable(removed);
    }
}
