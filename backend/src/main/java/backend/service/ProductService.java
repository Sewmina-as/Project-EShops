package backend.service;

import backend.config.AppProperties;
import backend.dto.AdminProductResponse;
import backend.dto.PageResponse;
import backend.dto.ProductRequest;
import backend.dto.ProductResponse;
import backend.exception.BadRequestException;
import backend.exception.ResourceNotFoundException;
import backend.model.Category;
import backend.model.Product;
import backend.repository.CategoryRepository;
import backend.repository.PageResult;
import backend.repository.ProductRepository;
import backend.repository.ProductSearchQuery;
import backend.repository.ProductSort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Catalog business logic.
 *
 * <p>Public methods only ever expose active products. Admin methods can see and change everything;
 * "deleting" a product deactivates it so future order history keeps its references.
 * Transaction boundaries ({@code @Transactional}) are added when the database is connected.
 */
@Service
public class ProductService {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final CategoryService categoryService;
    private final String currency;
    private final Clock clock;

    public ProductService(ProductRepository products, CategoryRepository categories, CategoryService categoryService,
                          AppProperties props, Clock clock) {
        this.products = products;
        this.categories = categories;
        this.categoryService = categoryService;
        this.currency = props.catalog().currency();
        this.clock = clock;
    }

    // ------------------------------------------------------------------ public reads

    /** One page of active products. An unknown category slug yields an empty page, not an error. */
    public PageResponse<ProductResponse> searchPublic(CatalogQuery q) {
        return search(q, Boolean.TRUE, true);
    }

    /** @throws ResourceNotFoundException if the product does not exist or is inactive */
    public ProductResponse getPublic(Long id) {
        Product p = products.findById(id).filter(Product::active)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return ProductResponse.from(p, categoryOf(p), currency);
    }

    /** Public views of the given products in the given order; missing or inactive products are skipped. */
    public List<ProductResponse> getPublicByIds(List<Long> ids) {
        Map<Long, Category> cats = categoryMap();
        return ids.stream()
                .map(products::findById)
                .flatMap(Optional::stream)
                .filter(Product::active)
                .map(p -> ProductResponse.from(p, cats.get(p.categoryId()), currency))
                .toList();
    }

    /** Featured products, most popular first. */
    public List<ProductResponse> featured(int limit) {
        return topN(new ProductSearchQuery(null, null, null, null, null, true, false, true, ProductSort.POPULAR, 0, limit));
    }

    /** Best-selling active products. */
    public List<ProductResponse> bestSelling(int limit) {
        return topN(new ProductSearchQuery(null, null, null, null, null, null, false, true, ProductSort.POPULAR, 0, limit));
    }

    // ------------------------------------------------------------------ admin

    /** Admin list: includes inactive products unless {@code active} is given. */
    public PageResponse<AdminProductResponse> searchAdmin(CatalogQuery q, Boolean active) {
        Optional<Long> categoryId = resolveCategory(q.categorySlug(), false);
        if (q.categorySlug() != null && categoryId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        PageResult<Product> result = products.search(toRepositoryQuery(q, categoryId.orElse(null), active));
        Map<Long, Category> cats = categoryMap();
        List<AdminProductResponse> items = result.items().stream()
                .map(p -> AdminProductResponse.from(p, cats.get(p.categoryId()), currency)).toList();
        return PageResponse.of(items, q.page(), q.size(), result.totalItems());
    }

    public AdminProductResponse getAdmin(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return AdminProductResponse.from(p, categoryOf(p), currency);
    }

    public AdminProductResponse create(ProductRequest r) {
        validate(r);
        Instant now = clock.instant();
        Product stored = products.insert(new Product(null, r.name().trim(), r.description(), r.brand(), r.price(),
                r.originalPrice(), r.categoryId(), r.imageUrl(), 0.0, 0, r.stock(), 0,
                Boolean.TRUE.equals(r.featured()), r.active() == null || r.active(), now, now));
        return AdminProductResponse.from(stored, categoryOf(stored), currency);
    }

    /** Replaces the editable fields; rating, review count and sales figures are preserved. */
    public AdminProductResponse update(Long id, ProductRequest r) {
        Product existing = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
        validate(r);
        Product updated = new Product(id, r.name().trim(), r.description(), r.brand(), r.price(), r.originalPrice(),
                r.categoryId(), r.imageUrl(), existing.rating(), existing.reviewCount(), r.stock(),
                existing.soldCount(), Boolean.TRUE.equals(r.featured()), r.active() == null || r.active(),
                existing.createdAt(), clock.instant());
        products.update(updated);
        return AdminProductResponse.from(updated, categoryOf(updated), currency);
    }

    /** Soft delete: hides the product from the public catalog. Idempotent. */
    public void deactivate(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
        if (p.active()) {
            products.update(new Product(p.id(), p.name(), p.description(), p.brand(), p.price(), p.originalPrice(),
                    p.categoryId(), p.imageUrl(), p.rating(), p.reviewCount(), p.stock(), p.soldCount(),
                    p.featured(), false, p.createdAt(), clock.instant()));
        }
    }

    // ------------------------------------------------------------------ helpers

    private PageResponse<ProductResponse> search(CatalogQuery q, Boolean active, boolean activeCategoriesOnly) {
        Optional<Long> categoryId = resolveCategory(q.categorySlug(), activeCategoriesOnly);
        if (q.categorySlug() != null && categoryId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        PageResult<Product> result = products.search(toRepositoryQuery(q, categoryId.orElse(null), active));
        Map<Long, Category> cats = categoryMap();
        List<ProductResponse> items = result.items().stream()
                .map(p -> ProductResponse.from(p, cats.get(p.categoryId()), currency)).toList();
        return PageResponse.of(items, q.page(), q.size(), result.totalItems());
    }

    private List<ProductResponse> topN(ProductSearchQuery query) {
        Map<Long, Category> cats = categoryMap();
        return products.search(query).items().stream()
                .map(p -> ProductResponse.from(p, cats.get(p.categoryId()), currency)).toList();
    }

    private Optional<Long> resolveCategory(String slug, boolean activeOnly) {
        if (slug == null) {
            return Optional.empty();
        }
        return activeOnly
                ? categoryService.findActiveIdBySlug(slug)
                : categories.findBySlug(slug).map(Category::id);
    }

    private ProductSearchQuery toRepositoryQuery(CatalogQuery q, Long categoryId, Boolean active) {
        if (q.minPrice() != null && q.maxPrice() != null && q.minPrice().compareTo(q.maxPrice()) > 0) {
            throw new BadRequestException("minPrice must not be greater than maxPrice.");
        }
        return new ProductSearchQuery(q.q(), categoryId, q.minPrice(), q.maxPrice(),
                q.minRating() == null ? null : q.minRating().doubleValue(), q.featured(), q.inStockOnly(),
                active, q.sort(), q.page(), q.size());
    }

    private void validate(ProductRequest r) {
        if (r.originalPrice() != null && r.originalPrice().compareTo(r.price()) < 0) {
            throw new BadRequestException("originalPrice must not be lower than price.");
        }
        categories.findById(r.categoryId()).filter(Category::active)
                .orElseThrow(() -> new BadRequestException("The category does not exist or is inactive."));
    }

    private Category categoryOf(Product p) {
        return categories.findById(p.categoryId()).orElse(null);
    }

    private Map<Long, Category> categoryMap() {
        return categories.findAll().stream().collect(Collectors.toMap(Category::id, Function.identity()));
    }
}
