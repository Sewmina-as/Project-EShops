package backend.dto;

import backend.model.Category;
import backend.model.Product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Admin view of a product: the public fields plus stock, sales, active flag and timestamps. */
public record AdminProductResponse(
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
        double rating,
        int reviewCount,
        int stock,
        int soldCount,
        boolean featured,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        UUID storeId,
        String storeName) {

    public static AdminProductResponse from(Product p, Category c, String currency, String storeName) {
        return new AdminProductResponse(p.id(), p.name(), p.description(), p.brand(), p.price(), p.originalPrice(),
                p.discountPercent(), currency, p.imageUrl(), p.categoryId(), c == null ? null : c.name(),
                p.rating(), p.reviewCount(), p.stock(), p.soldCount(), p.featured(), p.active(),
                p.createdAt(), p.updatedAt(), p.storeId(), storeName);
    }
}
