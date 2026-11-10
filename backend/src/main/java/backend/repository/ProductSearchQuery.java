package backend.repository;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Everything the repository needs to find one page of products. Null filter fields mean "no filter".
 *
 * @param q           whitespace-separated words; every word must appear in name, brand or description (case-insensitive)
 * @param categoryId  restrict to one category
 * @param minPrice    inclusive lower price bound
 * @param maxPrice    inclusive upper price bound
 * @param minRating   inclusive lower rating bound
 * @param featured    restrict to (non-)featured products
 * @param inStockOnly only products with stock &gt; 0
 * @param active      TRUE = only active (public), FALSE = only inactive, null = both (admin)
 * @param sort        sort order
 * @param page        zero-based page index
 * @param size        page size
 * @param storeId     restrict to one store's products (null = any seller)
 */
public record ProductSearchQuery(
        String q,
        Long categoryId,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Double minRating,
        Boolean featured,
        boolean inStockOnly,
        Boolean active,
        ProductSort sort,
        int page,
        int size,
        UUID storeId) {
}
