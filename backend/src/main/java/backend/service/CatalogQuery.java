package backend.service;

import backend.repository.ProductSort;

import java.math.BigDecimal;

/**
 * A product search as received from the web layer (category by slug, ratings as decimals).
 * The service translates it into a repository query.
 */
public record CatalogQuery(
        String q,
        String categorySlug,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal minRating,
        Boolean featured,
        boolean inStockOnly,
        ProductSort sort,
        int page,
        int size,
        String storeSlug) {
}
