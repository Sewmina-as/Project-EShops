package backend.repository;

import backend.model.Product;

import java.util.Map;
import java.util.Optional;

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

    /** @return true if any product (active or not) belongs to the category */
    boolean existsByCategoryId(Long categoryId);

    /** @return number of active products per category id (categories without products are absent) */
    Map<Long, Long> countActiveByCategory();
}
