package backend.repository;

import backend.model.Product;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage abstraction for products. Services depend only on this interface; the in-memory
 * implementation is replaced by a JPA one (Specifications / Querydsl for {@link #search}) when
 * PostgreSQL is connected.
 */
public interface ProductRepository {

    /** Finds one page of products matching the query. */
    PageResult<Product> search(ProductSearchQuery query);

    /** @return the product regardless of its active flag */
    Optional<Product> findById(Long id);

    /** Stores a new product and returns it with its assigned id. */
    Product insert(Product product);

    /** Replaces an existing product (matched by id). @return false if it does not exist */
    boolean update(Product product);

    /**
     * Atomically reserves stock for several products: either every product has enough stock and all
     * are decremented (and their sold counts raised), or nothing changes. Inactive products cannot be reserved.
     * SQL equivalent: one transaction with {@code UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?}
     * per row, processed in id order to avoid deadlocks, rolled back if any row is not updated.
     *
     * @return empty on success, otherwise one entry per product that could not be reserved
     */
    List<StockShortfall> reserveStock(Map<Long, Integer> quantities);

    /** Gives previously reserved units back (stock up, sold count down). Unknown products are ignored. */
    void releaseStock(Map<Long, Integer> quantities);

    /**
     * Atomically adjusts a product's rating statistics after a review was added (+1, rating), edited
     * (0, new minus old) or removed (-1, minus rating). The average is recomputed from the running
     * sum so it stays consistent with the seed values. Unknown products are ignored.
     */
    void applyReviewChange(Long productId, int countDelta, double ratingSumDelta);

    /** Switches a product's visibility without touching stock or sales figures. @return false if unknown */
    boolean setActive(Long id, boolean active, Instant now);

    /** Hides every product of the store from the public catalog (store suspended or rejected). @return how many changed */
    int deactivateByStore(UUID storeId, Instant now);

    /** @return true if any product (active or not) belongs to the category */
    boolean existsByCategoryId(Long categoryId);

    /** @return number of active products per category id (categories without products are absent) */
    Map<Long, Long> countActiveByCategory();
}
