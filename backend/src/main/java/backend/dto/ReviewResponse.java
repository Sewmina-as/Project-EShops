package backend.dto;

import backend.model.Review;

import java.time.Instant;
import java.util.UUID;

/** Public view of a review. The author is shown by display name only (no user id or email). */
public record ReviewResponse(
        UUID id,
        Long productId,
        String authorName,
        int rating,
        String title,
        String comment,
        Instant createdAt,
        Instant updatedAt) {

    public static ReviewResponse from(Review r) {
        return new ReviewResponse(r.id(), r.productId(), r.authorName(), r.rating(), r.title(), r.comment(),
                r.createdAt(), r.updatedAt());
    }
}
