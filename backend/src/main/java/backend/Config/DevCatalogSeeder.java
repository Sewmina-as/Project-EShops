package backend.config;

import backend.model.Banner;
import backend.model.Category;
import backend.model.Product;
import backend.repository.BannerRepository;
import backend.repository.CategoryRepository;
import backend.repository.InMemoryBannerRepository;
import backend.repository.InMemoryCategoryRepository;
import backend.repository.InMemoryProductRepository;
import backend.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;

/**
 * <b>DEV PROFILE ONLY, PostgreSQL mode only.</b> Loads the same demo catalog as the in-memory mode (8 categories,
 * 31 products, 3 banners) into an <em>empty</em> database, so the demo data, the ids the tests rely on, and the
 * storefront look identical in both modes. It reuses the in-memory repositories' seed data instead of duplicating it,
 * and does nothing when categories already exist. Production starts with an empty catalog (create it through the admin API).
 */
@Component
@Profile("dev & !prod")
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
@Order(1) // before DevDataSeeder, whose vendor products need categories
public class DevCatalogSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevCatalogSeeder.class);

    private final CategoryRepository categories;
    private final ProductRepository products;
    private final BannerRepository banners;
    private final Clock clock;

    public DevCatalogSeeder(CategoryRepository categories, ProductRepository products, BannerRepository banners,
                            Clock clock) {
        this.categories = categories;
        this.products = products;
        this.banners = banners;
        this.clock = clock;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void run(ApplicationArguments args) {
        if (!categories.findAll().isEmpty()) {
            return; // already seeded (or a real catalog exists)
        }
        for (Category c : new InMemoryCategoryRepository().findAll()) {
            categories.insertIfSlugAbsent(new Category(null, c.slug(), c.name(), c.imageUrl(), c.displayOrder(),
                    c.active()));
        }
        // Inserted in id order so a fresh database gets the same ids as the in-memory mode (1..31).
        InMemoryProductRepository seed = new InMemoryProductRepository(clock);
        for (long id = 1; ; id++) {
            Optional<Product> product = seed.findById(id);
            if (product.isEmpty()) {
                break;
            }
            products.insert(product.get());
        }
        for (Banner b : new InMemoryBannerRepository().findAll()) {
            banners.insert(b);
        }
        log.warn("DEV demo catalog seeded into the database. Never use the dev profile in production.");
    }
}
