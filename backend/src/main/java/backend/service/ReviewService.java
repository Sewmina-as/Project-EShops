package backend.service;

import backend.dto.PageResponse;
import backend.dto.ReviewRequest;
import backend.dto.ReviewResponse;
import backend.exception.ApiException;
import backend.exception.ConflictException;
import backend.exception.ErrorCode;
import backend.exception.ResourceNotFoundException;
import backend.model.Product;
import backend.model.Review;
import backend.model.Store;
import backend.repository.OrderRepository;
import backend.repository.PageResult;
import backend.repository.ProductRepository;
import backend.repository.ReviewRepository;
import backend.repository.ReviewSort;
import backend.repository.StoreRepository;
import backend.util.TextSanitizer;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Product reviews.
 *
 * <p>Rules: only customers with a DELIVERED order containing the product may review it (verified
 * purchase), one review per customer and product, authors can edit and delete their own review, admins
 * can delete any. The product's average rating and review count are kept in step on every change.
 */
@Service
public class ReviewService {

    private final ReviewRepository reviews;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final UserService users;
    private final StoreRepository stores;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, ProductRepository products, OrderRepository orders,
                         UserService users, StoreRepository stores, Clock clock) {
        this.reviews = reviews;
        this.products = products;
        this.orders = orders;
        this.users = users;
        this.stores = stores;
        this.clock = clock;
    }

    public ReviewResponse create(UUID userId, Long productId, ReviewRequest request) {
        Product product = requireActiveProduct(productId);
        if (product.storeId() != null && stores.findByOwner(userId).map(Store::id).filter(product.storeId()::equals)
                .isPresent()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "You cannot review your own products.");
        }
        if (!orders.existsDeliveredPurchase(userId, productId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Only customers who received this product can review it.");
        }
        Instant now = clock.instant();
        Review review = new Review(UUID.randomUUID(), productId, userId, displayName(users.getById(userId).getFullName()),
                request.rating(), TextSanitizer.clean(request.title()), TextSanitizer.clean(request.comment()), now, now);
        if (!reviews.insertIfAbsent(review)) {
            throw new ConflictException("You have already reviewed this product. Edit your review instead.");
        }
        products.applyReviewChange(productId, 1, review.rating());
        return ReviewResponse.from(review);
    }

    public PageResponse<ReviewResponse> listForProduct(Long productId, ReviewSort sort, int page, int size) {
        requireActiveProduct(productId);
        return toPage(reviews.findByProduct(productId, sort, page, size), page, size);
    }

    public PageResponse<ReviewResponse> listMine(UUID userId, int page, int size) {
        return toPage(reviews.findByUser(userId, page, size), page, size);
    }

    /** Replaces rating, title and text of the caller's own review. */
    public ReviewResponse update(UUID userId, UUID reviewId, ReviewRequest request) {
        Review current = reviews.findById(reviewId).orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));
        if (!current.userId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "You can only change your own reviews.");
        }
        Review updated = new Review(current.id(), current.productId(), current.userId(), current.authorName(),
                request.rating(), TextSanitizer.clean(request.title()), TextSanitizer.clean(request.comment()),
                current.createdAt(), clock.instant());
        if (!reviews.replaceIfUnchanged(current, updated)) {
            throw new ConflictException("The review was changed by another request. Please reload and retry.");
        }
        products.applyReviewChange(current.productId(), 0, updated.rating() - current.rating());
        return ReviewResponse.from(updated);
    }

    /** Deletes a review; allowed for its author and for administrators. */
    public void delete(UUID actorId, boolean admin, UUID reviewId) {
        Review current = reviews.findById(reviewId).orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));
        if (!admin && !current.userId().equals(actorId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "You can only delete your own reviews.");
        }
        reviews.deleteById(reviewId)
                .ifPresent(removed -> products.applyReviewChange(removed.productId(), -1, -removed.rating()));
    }

    // ------------------------------------------------------------------ helpers

    private Product requireActiveProduct(Long productId) {
        return products.findById(productId).filter(Product::active)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
    }

    private static PageResponse<ReviewResponse> toPage(PageResult<Review> result, int page, int size) {
        return PageResponse.of(result.items().stream().map(ReviewResponse::from).toList(), page, size,
                result.totalItems());
    }

    /** "Ada Lovelace" becomes "Ada L."; a single name stays as it is. */
    static String displayName(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length < 2) {
            return parts[0];
        }
        return parts[0] + " " + Character.toUpperCase(parts[parts.length - 1].charAt(0)) + ".";
    }
}
