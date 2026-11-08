package backend.model;

import java.math.BigDecimal;

/**
 * Domain model for a catalog product (as shown on the storefront home page).
 *
 * <p>Immutable record, deliberately free of persistence annotations. When the database
 * is connected, a separate JPA entity will be added in the repository layer and mapped
 * to/from this type, so storage concerns never leak into services and controllers.
 *
 * @param id       unique identifier
 * @param name     display name
 * @param price    unit price; BigDecimal because money must never use floating point
 * @param imageUrl product image location
 * @param category category name (string for now; normalised table is an open design item)
 * @param rating   average star rating, 0.0 - 5.0
 */
public record Product(
        Long id,
        String name,
        BigDecimal price,
        String imageUrl,
        String category,
        Double rating) {
}
