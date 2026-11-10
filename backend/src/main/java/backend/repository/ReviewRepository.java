package backend.repository;

import backend.model.Review;

import java.util.Optional;
import java.util.UUID;

/** Storage abstraction for reviews. One review per (user, product): a UNIQUE constraint in SQL. */
public interface ReviewRepository {

    Optional<Review> findById(UUID id);

    PageResult<Review> findByProduct(Long productId, ReviewSort sort, int page, int size);

    /** A user's own reviews, newest first. */
    PageResult<Review> findByUser(UUID userId, int page, int size);

    /** Atomically inserts unless the user already reviewed the product. @return false if a review exists */
    boolean insertIfAbsent(Review review);

    /** Replaces {@code expected} by {@code updated} only if the stored review still equals {@code expected}. */
    boolean replaceIfUnchanged(Review expected, Review updated);

    /** Removes the review. @return the removed review, or empty if it did not exist */
    Optional<Review> deleteById(UUID id);
}
