package backend.dto;

import backend.model.Category;
import backend.model.Product;

import java.math.BigDecimal;

/**
 * Public API representation of a product.
 *
 * <p>Backwards compatible with Phase 1 (same field names for id, name, price, imageUrl, category,
 * rating) with additional storefront fields. Exact stock numbers are not exposed publicly, only {@code inStock}.
 *
 * @param category     category display name
 * @param categorySlug category slug for links such as {@code /category/electronics}
 * @param discountPercent whole-number discount, null when not discounted
 * @param currency     ISO-4217 code of all prices
 * @param soldBy       seller display name ("ShopKart" for the platform's own products)
 * @param storeSlug    slug of the selling store for links such as {@code /store/acme}, null for the platform
 */
public record ProductResponse(
        Long id,
        String name,
        String description,
        String brand,
        BigDecimal price,
        BigDecimal originalPrice,
        Integer discountPercent,
        String currency,
        String imageUrl,
        Long categoryId,
        String category,
        String categorySlug,
        double rating,
        int reviewCount,
        boolean inStock,
        boolean featured,
        String soldBy,
        String storeSlug) {

    /** Maps a product (and its category, which may be null if data is inconsistent). */
    public static ProductResponse from(Product p, Category c, String currency, String soldBy, String storeSlug) {
        return new ProductResponse(p.id(), p.name(), p.description(), p.brand(), p.price(), p.originalPrice(),
                p.discountPercent(), currency, p.imageUrl(), p.categoryId(),
                c == null ? null : c.name(), c == null ? null : c.slug(),
                p.rating(), p.reviewCount(), p.inStock(), p.featured(), soldBy, storeSlug);
    }
}
