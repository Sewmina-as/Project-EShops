package backend.repository;

import backend.model.Product;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Temporary read-only repository holding dummy data that mirrors the storefront home page.
 * Image URLs are third-party placeholders (picsum.photos) for development only.
 * Remove this class when the database implementation is introduced.
 */
@Repository
public class InMemoryProductRepository implements ProductRepository {

    private final List<Product> products = List.of(
            product(1L, "iPhone 15 Smartphone", "69999", "Electronics", 4.5),
            product(2L, "Noise Smartwatch Pro 5", "4499", "Electronics", 4.3),
            product(3L, "AirPods Pro 2nd Gen", "18999", "Electronics", 4.6),
            product(4L, "Running Shoes Men", "2999", "Fashion", 4.2),
            product(5L, "Backpack Travel Bag", "1499", "Fashion", 4.1),
            product(6L, "Wireless Headphones", "2399", "Electronics", 4.4),
            product(7L, "Men's T-Shirt", "799", "Fashion", 4.0),
            product(8L, "Coffee Maker", "3499", "Home & Living", 4.3),
            product(9L, "Women's Handbag", "1999", "Fashion", 4.6),
            product(10L, "Smart LED TV", "24999", "Electronics", 4.5));

    @Override
    public List<Product> findAll() {
        return products;
    }

    @Override
    public Optional<Product> findById(Long id) {
        return products.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /** Small factory keeping the dummy-data table above readable. */
    private static Product product(Long id, String name, String price, String category, double rating) {
        return new Product(id, name, new BigDecimal(price),
                "https://picsum.photos/seed/shopkart-" + id + "/400/400", category, rating);
    }
}
