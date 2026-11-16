package backend.repository;

import backend.model.Category;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Temporary in-memory category store with dummy data mirroring the storefront's category row.
 * Methods are synchronized so slug uniqueness holds under concurrent admin calls.
 * Remove the seed data when the database is connected.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryCategoryRepository implements CategoryRepository {

    // Ids 1-8 are referenced by InMemoryProductRepository's seed data.
    private final TreeMap<Long, Category> byId = new TreeMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public InMemoryCategoryRepository() {
        seed("electronics", "Electronics", 1);
        seed("fashion", "Fashion", 2);
        seed("home-living", "Home & Living", 3);
        seed("beauty", "Beauty", 4);
        seed("sports", "Sports", 5);
        seed("toys", "Toys", 6);
        seed("books", "Books", 7);
        seed("grocery", "Grocery", 8);
    }

    private void seed(String slug, String name, int order) {
        long id = sequence.incrementAndGet();
        byId.put(id, new Category(id, slug, name, "https://picsum.photos/seed/cat-" + slug + "/200/200", order, true));
    }

    @Override
    public synchronized List<Category> findAll() {
        return new ArrayList<>(byId.values());
    }

    @Override
    public synchronized Optional<Category> findById(Long id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public synchronized Optional<Category> findBySlug(String slug) {
        return byId.values().stream().filter(c -> c.slug().equals(slug)).findFirst();
    }

    @Override
    public synchronized Optional<Category> insertIfSlugAbsent(Category category) {
        if (findBySlug(category.slug()).isPresent()) {
            return Optional.empty();
        }
        Category stored = category.withId(sequence.incrementAndGet());
        byId.put(stored.id(), stored);
        return Optional.of(stored);
    }

    @Override
    public synchronized boolean updateIfSlugFree(Category category) {
        if (!byId.containsKey(category.id())) {
            return false;
        }
        boolean taken = byId.values().stream()
                .anyMatch(c -> c.slug().equals(category.slug()) && !c.id().equals(category.id()));
        if (taken) {
            return false;
        }
        byId.put(category.id(), category);
        return true;
    }

    @Override
    public synchronized boolean deleteById(Long id) {
        return byId.remove(id) != null;
    }
}
