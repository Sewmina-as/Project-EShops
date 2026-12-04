package backend.repository;

import backend.model.Product;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * Temporary in-memory product store with 31 dummy products (one out of stock, one inactive) so
 * filtering, sorting and pagination can be exercised. Text search matches name, brand and
 * description. Remove the seed data and replace this class with a JPA implementation when the
 * database is connected.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryProductRepository implements ProductRepository {

    private final Map<Long, Product> products = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public InMemoryProductRepository(Clock clock) {
        Instant now = clock.instant();
        // Category ids: 1 Electronics, 2 Fashion, 3 Home & Living, 4 Beauty, 5 Sports, 6 Toys, 7 Books, 8 Grocery
        //   name, brand, price, originalPrice, category, rating, reviews, stock, sold, featured
        seed(now, "iPhone 15 Smartphone", "Apple", "69999", "79999", 1, 4.5, 1240, 25, 540, true, true);
        seed(now, "Noise Smartwatch Pro 5", "Noise", "4499", "5999", 1, 4.3, 856, 80, 900, true, true);
        seed(now, "AirPods Pro 2nd Gen", "Apple", "18999", "24900", 1, 4.6, 2310, 40, 700, true, true);
        seed(now, "Running Shoes Men", "Stride", "2999", "4499", 2, 4.2, 642, 120, 350, true, true);
        seed(now, "Backpack Travel Bag", "Wanderly", "1499", "2299", 2, 4.1, 389, 200, 260, true, true);
        seed(now, "Wireless Headphones", "Boomtone", "2399", "3999", 1, 4.4, 1820, 150, 2100, false, true);
        seed(now, "Men's T-Shirt", "UrbanFit", "799", "1199", 2, 4.0, 3450, 500, 3400, false, true);
        seed(now, "Coffee Maker", "BrewMate", "3499", "4999", 3, 4.3, 980, 60, 1800, false, true);
        seed(now, "Women's Handbag", "Velora", "1999", "2999", 2, 4.6, 1510, 90, 1950, false, true);
        seed(now, "Smart LED TV", "Visionix", "24999", "34999", 1, 4.5, 2205, 30, 1700, false, true);
        seed(now, "Bluetooth Speaker", "Boomtone", "1799", null, 1, 4.2, 720, 110, 640, false, true);
        seed(now, "Denim Jacket", "UrbanFit", "3499", "4999", 2, 4.1, 410, 70, 220, false, true);
        seed(now, "Leather Wallet", "Velora", "999", "1499", 2, 4.3, 880, 300, 760, false, true);
        seed(now, "Non-stick Cookware Set", "BrewMate", "2799", "3999", 3, 4.4, 640, 55, 430, false, true);
        seed(now, "Table Lamp", "Lumio", "1299", null, 3, 4.0, 215, 140, 190, false, true);
        seed(now, "Cotton Bedsheet Set", "Homeroot", "1899", "2599", 3, 4.5, 530, 85, 480, false, true);
        seed(now, "Face Serum", "Glowlab", "1299", "1799", 4, 4.4, 1120, 160, 1250, false, true);
        seed(now, "Hair Dryer", "Velora", "1999", "2799", 4, 4.1, 470, 75, 330, false, true);
        seed(now, "Eau de Parfum", "Velora", "2499", "3499", 4, 4.5, 690, 65, 510, false, true);
        seed(now, "Yoga Mat", "Stride", "999", "1499", 5, 4.2, 1330, 220, 980, false, true);
        seed(now, "Dumbbell Set", "Stride", "3999", "5499", 5, 4.3, 360, 35, 210, false, true);
        seed(now, "Football", "Stride", "899", null, 5, 4.0, 275, 130, 300, false, true);
        seed(now, "Building Blocks Set", "Playhouse", "1499", "1999", 6, 4.6, 940, 95, 820, false, true);
        seed(now, "RC Racing Car", "Playhouse", "2299", "2999", 6, 4.1, 310, 0, 150, false, true);
        seed(now, "Atomic Habits", "Penguin", "1299", "1699", 7, 4.8, 5120, 400, 4100, false, true);
        seed(now, "The Pragmatic Programmer", "Addison-Wesley", "3499", null, 7, 4.7, 1960, 45, 620, false, true);
        seed(now, "Organic Green Tea", "Leafy", "599", "799", 8, 4.3, 820, 350, 1500, false, true);
        seed(now, "Ceylon Cinnamon Sticks", "Spice Isle", "449", null, 8, 4.7, 1260, 280, 1700, false, true);
        seed(now, "Wireless Mouse", "Clicko", "1299", "1799", 1, 4.2, 1450, 190, 1350, false, true);
        seed(now, "Mechanical Keyboard", "Clicko", "5999", "7499", 1, 4.5, 780, 50, 410, false, true);
        seed(now, "Discontinued Radio", "Retrosound", "3999", null, 1, 3.9, 120, 5, 40, false, false);
    }

    private void seed(Instant now, String name, String brand, String price, String original, long categoryId,
                      double rating, int reviews, int stock, int sold, boolean featured, boolean active) {
        long id = sequence.incrementAndGet();
        // Higher id = newer, so the NEWEST sort is predictable.
        Instant created = now.minus(40 - id, ChronoUnit.DAYS);
        products.put(id, new Product(id, name, name + " from the " + brand + " collection.", brand,
                new BigDecimal(price), original == null ? null : new BigDecimal(original), categoryId,
                "https://picsum.photos/seed/shopkart-" + id + "/400/400", rating, reviews, stock, sold,
                featured, active, created, created, null));
    }

    @Override
    public PageResult<Product> search(ProductSearchQuery query) {
        List<Product> matches = products.values().stream()
                .filter(filterFor(query))
                .sorted(comparatorFor(query.sort()))
                .toList();

        long total = matches.size();
        long from = (long) query.page() * query.size();
        if (from >= total) {
            return new PageResult<>(List.of(), total);
        }
        int to = (int) Math.min(total, from + query.size());
        return new PageResult<>(matches.subList((int) from, to), total);
    }

    private static Predicate<Product> filterFor(ProductSearchQuery q) {
        List<String> terms = q.q() == null ? List.of() : Arrays.stream(q.q().toLowerCase(Locale.ROOT).trim().split("\\s+"))
                .filter(t -> !t.isEmpty()).toList();

        return p -> {
            if (q.active() != null && p.active() != q.active()) {
                return false;
            }
            if (q.categoryId() != null && !q.categoryId().equals(p.categoryId())) {
                return false;
            }
            if (q.storeId() != null && !q.storeId().equals(p.storeId())) {
                return false;
            }
            if (q.minPrice() != null && p.price().compareTo(q.minPrice()) < 0) {
                return false;
            }
            if (q.maxPrice() != null && p.price().compareTo(q.maxPrice()) > 0) {
                return false;
            }
            if (q.minRating() != null && p.rating() < q.minRating()) {
                return false;
            }
            if (q.featured() != null && p.featured() != q.featured()) {
                return false;
            }
            if (q.inStockOnly() && !p.inStock()) {
                return false;
            }
            if (!terms.isEmpty()) {
                String haystack = (p.name() + " " + (p.brand() == null ? "" : p.brand()) + " "
                        + (p.description() == null ? "" : p.description())).toLowerCase(Locale.ROOT);
                for (String term : terms) {
                    if (!haystack.contains(term)) {
                        return false;
                    }
                }
            }
            return true;
        };
    }

    private static Comparator<Product> comparatorFor(ProductSort sort) {
        Comparator<Product> byIdAsc = Comparator.comparing(Product::id);
        return switch (sort == null ? ProductSort.NEWEST : sort) {
            case NEWEST -> Comparator.comparing(Product::createdAt).thenComparing(Product::id).reversed();
            case PRICE_ASC -> Comparator.comparing(Product::price).thenComparing(byIdAsc);
            case PRICE_DESC -> Comparator.comparing(Product::price).reversed().thenComparing(byIdAsc);
            case RATING -> Comparator.comparingDouble(Product::rating).thenComparingInt(Product::reviewCount)
                    .reversed().thenComparing(byIdAsc);
            case POPULAR -> Comparator.comparingInt(Product::soldCount).reversed().thenComparing(byIdAsc);
            case NAME_ASC -> Comparator.comparing(Product::name, String.CASE_INSENSITIVE_ORDER).thenComparing(byIdAsc);
        };
    }

    @Override
    public Optional<Product> findById(Long id) {
        return Optional.ofNullable(products.get(id));
    }

    @Override
    public synchronized List<StockShortfall> reserveStock(Map<Long, Integer> quantities) {
        List<StockShortfall> shortfalls = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            Product p = products.get(e.getKey());
            int available = (p == null || !p.active()) ? 0 : p.stock();
            if (available < e.getValue()) {
                shortfalls.add(new StockShortfall(e.getKey(), e.getValue(), available));
            }
        }
        if (!shortfalls.isEmpty()) {
            return shortfalls;
        }
        // Check passed for every product: apply all changes (still inside the lock, so all-or-nothing).
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            Product p = products.get(e.getKey());
            products.put(p.id(), p.withStock(p.stock() - e.getValue(), p.soldCount() + e.getValue()));
        }
        return List.of();
    }

    @Override
    public synchronized void releaseStock(Map<Long, Integer> quantities) {
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            Product p = products.get(e.getKey());
            if (p != null) {
                products.put(p.id(), p.withStock(p.stock() + e.getValue(), Math.max(0, p.soldCount() - e.getValue())));
            }
        }
    }

    @Override
    public synchronized boolean setActive(Long id, boolean active, Instant now) {
        Product p = products.get(id);
        if (p == null) {
            return false;
        }
        products.put(id, new Product(p.id(), p.name(), p.description(), p.brand(), p.price(), p.originalPrice(),
                p.categoryId(), p.imageUrl(), p.rating(), p.reviewCount(), p.stock(), p.soldCount(), p.featured(),
                active, p.createdAt(), now, p.storeId()));
        return true;
    }

    @Override
    public synchronized int deactivateByStore(java.util.UUID storeId, Instant now) {
        int changed = 0;
        for (Product p : new ArrayList<>(products.values())) {
            if (storeId.equals(p.storeId()) && p.active()) {
                products.put(p.id(), new Product(p.id(), p.name(), p.description(), p.brand(), p.price(),
                        p.originalPrice(), p.categoryId(), p.imageUrl(), p.rating(), p.reviewCount(), p.stock(),
                        p.soldCount(), p.featured(), false, p.createdAt(), now, p.storeId()));
                changed++;
            }
        }
        return changed;
    }

    @Override
    public synchronized void applyReviewChange(Long productId, int countDelta, double ratingSumDelta) {
        Product p = products.get(productId);
        if (p == null) {
            return;
        }
        double sum = p.rating() * p.reviewCount() + ratingSumDelta;
        int count = Math.max(0, p.reviewCount() + countDelta);
        double average = count == 0 ? 0.0 : Math.min(5.0, Math.max(0.0, Math.round(sum / count * 100.0) / 100.0));
        products.put(productId, p.withRating(average, count));
    }

    @Override
    public synchronized Product insert(Product product) {
        Product stored = product.withId(sequence.incrementAndGet());
        products.put(stored.id(), stored);
        return stored;
    }

    @Override
    public synchronized boolean update(Product product) {
        return products.replace(product.id(), product) != null;
    }

    @Override
    public boolean existsByCategoryId(Long categoryId) {
        return products.values().stream().anyMatch(p -> p.categoryId().equals(categoryId));
    }

    @Override
    public Map<Long, Long> countActiveByCategory() {
        Map<Long, Long> counts = new HashMap<>();
        products.values().stream().filter(Product::active)
                .forEach(p -> counts.merge(p.categoryId(), 1L, Long::sum));
        return counts;
    }
}
