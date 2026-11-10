package backend.model;

import java.time.Instant;
import java.util.UUID;

/**
 * A customer review. Only customers with a DELIVERED order containing the product can write one,
 * and each customer can review a product once.
 *
 * @param id         unique id
 * @param productId  reviewed product
 * @param userId     author (never exposed publicly)
 * @param authorName public display name such as "Ada L."
 * @param rating     1 to 5 stars
 * @param title      optional headline
 * @param comment    review text
 * @param createdAt  creation time
 * @param updatedAt  last edit time
 */
public record Review(
        UUID id,
        Long productId,
        UUID userId,
        String authorName,
        int rating,
        String title,
        String comment,
        Instant createdAt,
        Instant updatedAt) {
}
