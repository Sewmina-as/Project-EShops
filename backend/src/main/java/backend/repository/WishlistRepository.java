package backend.repository;

import backend.model.WishlistItem;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Storage abstraction for wishlists (a set of products per user). */
public interface WishlistRepository {

    /** Result of {@link #add}. */
    enum AddResult { ADDED, ALREADY_PRESENT, FULL }

    /** @return the user's items, most recently added first */
    List<WishlistItem> list(UUID userId);

    /** Adds the product unless it is present or the list already holds {@code maxItems}. */
    AddResult add(UUID userId, Long productId, Instant now, int maxItems);

    /** Removes the product (no error if absent). */
    void remove(UUID userId, Long productId);
}
