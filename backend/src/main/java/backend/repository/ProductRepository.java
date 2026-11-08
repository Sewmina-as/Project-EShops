package backend.repository;

import backend.model.Product;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for products.
 *
 * <p>Services depend only on this interface. Today it is backed by
 * {@link InMemoryProductRepository} (dummy data); when PostgreSQL is connected a JPA
 * implementation replaces it without changing any service or controller code.
 * Pagination, filtering and search are added in Phase 3 (catalog).
 */
public interface ProductRepository {

    /** @return all products ordered by id; never null */
    List<Product> findAll();

    /** @return the product, or empty if none has this id */
    Optional<Product> findById(Long id);
}
