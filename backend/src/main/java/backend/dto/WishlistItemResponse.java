package backend.dto;

import java.time.Instant;

/** A saved product with the time it was saved. */
public record WishlistItemResponse(Instant addedAt, ProductResponse product) {
}
