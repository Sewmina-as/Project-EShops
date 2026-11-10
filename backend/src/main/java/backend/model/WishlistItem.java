package backend.model;

import java.time.Instant;

/** A product saved to a user's wishlist and when it was saved. */
public record WishlistItem(Long productId, Instant addedAt) {
}
