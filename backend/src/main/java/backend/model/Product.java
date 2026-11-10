package backend.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * Domain model for a catalog product.
 *
 * <p>Immutable record, free of persistence annotations; a JPA entity is added with the database
 * and mapped to this type. Money uses BigDecimal (never floating point). Products are never
 * physically deleted: {@code active=false} hides them from the public catalog but keeps order history intact.
 *
 * @param id           unique id (null before the first save)
 * @param name         display name
 * @param description  long text, may be null
 * @param brand        brand name, may be null
 * @param price        current selling price
 * @param originalPrice price before discount, or null when not discounted
 * @param categoryId   owning category
 * @param imageUrl     main image (https URL or site-relative path)
 * @param rating       average star rating 0.0 - 5.0 (maintained by the reviews feature in Phase 5)
 * @param reviewCount  number of reviews
 * @param stock        units available (reservation/decrement arrives with orders in Phase 4)
 * @param soldCount    units sold; drives "best selling"
 * @param featured     shown in the "Featured Products" section
 * @param active       visible in the public catalog
 * @param createdAt    creation time
 * @param updatedAt    last change time
 * @param storeId      selling store, or null when the platform itself sells the product
 */
public record Product(
        Long id,
        String name,
        String description,
        String brand,
        BigDecimal price,
        BigDecimal originalPrice,
        Long categoryId,
        String imageUrl,
        double rating,
        int reviewCount,
        int stock,
        int soldCount,
        boolean featured,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        UUID storeId) {

    /** @return true when at least one unit is available */
    public boolean inStock() {
        return stock > 0;
    }

    /** @return whole-number discount percentage, or null when there is no discount */
    public Integer discountPercent() {
        if (originalPrice == null || originalPrice.compareTo(price) <= 0) {
            return null;
        }
        return originalPrice.subtract(price)
                .multiply(BigDecimal.valueOf(100))
                .divide(originalPrice, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    /** @return a copy with new stock and sold-count values (used by stock reservation and release) */
    public Product withStock(int newStock, int newSoldCount) {
        return new Product(id, name, description, brand, price, originalPrice, categoryId, imageUrl, rating,
                reviewCount, newStock, newSoldCount, featured, active, createdAt, updatedAt, storeId);
    }

    /** @return a copy with a new average rating and review count (used when reviews change) */
    public Product withRating(double newRating, int newReviewCount) {
        return new Product(id, name, description, brand, price, originalPrice, categoryId, imageUrl, newRating,
                newReviewCount, stock, soldCount, featured, active, createdAt, updatedAt, storeId);
    }

    /** @return a copy carrying the given id (used when the repository assigns ids) */
    public Product withId(Long newId) {
        return new Product(newId, name, description, brand, price, originalPrice, categoryId, imageUrl, rating,
                reviewCount, stock, soldCount, featured, active, createdAt, updatedAt, storeId);
    }
}
