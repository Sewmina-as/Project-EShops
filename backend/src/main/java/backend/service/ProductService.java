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
import backend.model.Store;
import backend.model.StoreStatus;
import backend.repository.CategoryRepository;
import backend.repository.PageResult;
import backend.repository.ProductRepository;
import backend.repository.ProductSearchQuery;
import backend.repository.ProductSort;
import backend.repository.StoreRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Catalog business logic for shoppers, administrators and vendors.
 *
 * <p>Public methods only ever expose active products of active sellers. Administrators can see and change
 * every product; a vendor can only see and change products of their own store (a product of another store looks
 * like a missing one). "Deleting" a product deactivates it so order history keeps its references.
 * Transaction boundaries ({@code @Transactional}) are added when the database is connected.
 */
@Service
public class ProductService {

    /** Display name of the seller for products without a vendor store. */
    public static final String PLATFORM_SELLER = "ShopKart";

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final CategoryService categoryService;
    private final StoreRepository stores;
    private final String currency;
    private final Clock clock;

    public ProductService(ProductRepository products, CategoryRepository categories, CategoryService categoryService,
                          StoreRepository stores, AppProperties props, Clock clock) {
        this.products = products;
        this.categories = categories;
        this.categoryService = categoryService;
        this.stores = stores;
        this.currency = props.catalog().currency();
        this.clock = clock;
    }

    // ------------------------------------------------------------------ public reads

    /** One page of active products. An unknown category or store slug yields an empty page, not an error. */
    public PageResponse<ProductResponse> searchPublic(CatalogQuery q) {
        Optional<Long> categoryId = resolveCategory(q.categorySlug(), true);
        if (q.categorySlug() != null && categoryId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        Optional<UUID> storeId = q.storeSlug() == null ? Optional.empty()
                : stores.findBySlug(q.storeSlug()).filter(s -> s.status() == StoreStatus.ACTIVE).map(Store::id);
        if (q.storeSlug() != null && storeId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        PageResult<Product> result = products.search(
                toRepositoryQuery(q, categoryId.orElse(null), storeId.orElse(null), Boolean.TRUE));
        return toPublicPage(result, q);
    }

    /** @throws ResourceNotFoundException if the product does not exist, is inactive or its seller is not active */
    public ProductResponse getPublic(Long id) {
        Product p = products.findById(id).filter(Product::active)
                .filter(this::sellerIsActive)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return toPublic(p, categoryMap(), storeMap());
    }

    /** Public views of the given products in the given order; missing, inactive or unsellable ones are skipped. */
    public List<ProductResponse> getPublicByIds(List<Long> ids) {
        Map<Long, Category> cats = categoryMap();
        Map<UUID, Store> storeMap = storeMap();
        return ids.stream()
                .map(products::findById)
                .flatMap(Optional::stream)
                .filter(Product::active)
                .filter(this::sellerIsActive)
                .map(p -> toPublic(p, cats, storeMap))
                .toList();
    }

    /** Featured products, most popular first. */
    public List<ProductResponse> featured(int limit) {
        return topN(new ProductSearchQuery(null, null, null, null, null, true, false, true, ProductSort.POPULAR, 0,
                limit, null));
    }

    /** Best-selling active products. */
    public List<ProductResponse> bestSelling(int limit) {
        return topN(new ProductSearchQuery(null, null, null, null, null, null, false, true, ProductSort.POPULAR, 0,
                limit, null));
    }

    // ------------------------------------------------------------------ administrators

    /** Admin list: includes inactive products and every seller unless filtered. */
    public PageResponse<AdminProductResponse> searchAdmin(CatalogQuery q, Boolean active) {
        Optional<Long> categoryId = resolveCategory(q.categorySlug(), false);
        if (q.categorySlug() != null && categoryId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        Optional<UUID> storeId = q.storeSlug() == null ? Optional.empty()
                : stores.findBySlug(q.storeSlug()).map(Store::id);
        if (q.storeSlug() != null && storeId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        return toAdminPage(products.search(toRepositoryQuery(q, categoryId.orElse(null), storeId.orElse(null), active)), q);
    }

    public AdminProductResponse getAdmin(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return toAdmin(p, storeMap());
    }

    /** Creates a platform-owned product. */
    public AdminProductResponse create(ProductRequest r) {
        return createProduct(null, r);
    }

    /** Replaces the editable fields of any product; rating, sales and the seller are preserved. */
    public AdminProductResponse update(Long id, ProductRequest r) {
        Product existing = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return updateProduct(existing, r);
    }

    /** Soft delete of any product. Idempotent. */
    public void deactivate(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
        deactivateProduct(p);
    }

    // ------------------------------------------------------------------ vendors (always scoped to one store)

    public PageResponse<AdminProductResponse> searchForStore(UUID storeId, CatalogQuery q, Boolean active) {
        Optional<Long> categoryId = resolveCategory(q.categorySlug(), false);
        if (q.categorySlug() != null && categoryId.isEmpty()) {
            return PageResponse.of(List.of(), q.page(), q.size(), 0);
        }
        return toAdminPage(products.search(toRepositoryQuery(q, categoryId.orElse(null), storeId, active)), q);
    }

    public AdminProductResponse getForStore(UUID storeId, Long id) {
        return toAdmin(ownedBy(storeId, id), storeMap());
    }

    public AdminProductResponse createForStore(UUID storeId, ProductRequest r) {
        return createProduct(storeId, r);
    }

    public AdminProductResponse updateForStore(UUID storeId, Long id, ProductRequest r) {
        return updateProduct(ownedBy(storeId, id), r);
    }

    public void deactivateForStore(UUID storeId, Long id) {
        deactivateProduct(ownedBy(storeId, id));
    }

    // ------------------------------------------------------------------ helpers

    private AdminProductResponse createProduct(UUID storeId, ProductRequest r) {
        validate(r);
        Instant now = clock.instant();
        Product stored = products.insert(new Product(null, r.name().trim(), r.description(), r.brand(), r.price(),
                r.originalPrice(), r.categoryId(), r.imageUrl(), 0.0, 0, r.stock(), 0,
                Boolean.TRUE.equals(r.featured()), r.active() == null || r.active(), now, now, storeId));
        return toAdmin(stored, storeMap());
    }

    private AdminProductResponse updateProduct(Product existing, ProductRequest r) {
        validate(r);
        Product updated = new Product(existing.id(), r.name().trim(), r.description(), r.brand(), r.price(),
                r.originalPrice(), r.categoryId(), r.imageUrl(), existing.rating(), existing.reviewCount(), r.stock(),
                existing.soldCount(), Boolean.TRUE.equals(r.featured()), r.active() == null || r.active(),
                existing.createdAt(), clock.instant(), existing.storeId());
        products.update(updated);
        return toAdmin(updated, storeMap());
    }

    private void deactivateProduct(Product p) {
        if (p.active()) {
            products.update(new Product(p.id(), p.name(), p.description(), p.brand(), p.price(), p.originalPrice(),
                    p.categoryId(), p.imageUrl(), p.rating(), p.reviewCount(), p.stock(), p.soldCount(),
                    p.featured(), false, p.createdAt(), clock.instant(), p.storeId()));
        }
    }

    /** A vendor's product, or 404 if it does not exist or belongs to another seller. */
    private Product ownedBy(UUID storeId, Long id) {
        return products.findById(id).filter(p -> storeId.equals(p.storeId()))
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    private boolean sellerIsActive(Product p) {
        return p.storeId() == null
                || stores.findById(p.storeId()).map(s -> s.status() == StoreStatus.ACTIVE).orElse(false);
    }

    private List<ProductResponse> topN(ProductSearchQuery query) {
        Map<Long, Category> cats = categoryMap();
        Map<UUID, Store> storeMap = storeMap();
        return products.search(query).items().stream().filter(this::sellerIsActive)
                .map(p -> toPublic(p, cats, storeMap)).toList();
    }

    private PageResponse<ProductResponse> toPublicPage(PageResult<Product> result, CatalogQuery q) {
        Map<Long, Category> cats = categoryMap();
        Map<UUID, Store> storeMap = storeMap();
        return PageResponse.of(result.items().stream().map(p -> toPublic(p, cats, storeMap)).toList(), q.page(),
                q.size(), result.totalItems());
    }

    private PageResponse<AdminProductResponse> toAdminPage(PageResult<Product> result, CatalogQuery q) {
        Map<UUID, Store> storeMap = storeMap();
        return PageResponse.of(result.items().stream().map(p -> toAdmin(p, storeMap)).toList(), q.page(), q.size(),
                result.totalItems());
    }

    private ProductResponse toPublic(Product p, Map<Long, Category> cats, Map<UUID, Store> storeMap) {
        Store store = p.storeId() == null ? null : storeMap.get(p.storeId());
        return ProductResponse.from(p, cats.get(p.categoryId()), currency,
                store == null ? PLATFORM_SELLER : store.name(), store == null ? null : store.slug());
    }

    private AdminProductResponse toAdmin(Product p, Map<UUID, Store> storeMap) {
        Store store = p.storeId() == null ? null : storeMap.get(p.storeId());
        return AdminProductResponse.from(p, categories.findById(p.categoryId()).orElse(null), currency,
                store == null ? PLATFORM_SELLER : store.name());
    }

    private Optional<Long> resolveCategory(String slug, boolean activeOnly) {
        if (slug == null) {
            return Optional.empty();
        }
        return activeOnly
                ? categoryService.findActiveIdBySlug(slug)
                : categories.findBySlug(slug).map(Category::id);
    }

    private ProductSearchQuery toRepositoryQuery(CatalogQuery q, Long categoryId, UUID storeId, Boolean active) {
        if (q.minPrice() != null && q.maxPrice() != null && q.minPrice().compareTo(q.maxPrice()) > 0) {
            throw new BadRequestException("minPrice must not be greater than maxPrice.");
        }
        return new ProductSearchQuery(q.q(), categoryId, q.minPrice(), q.maxPrice(),
                q.minRating() == null ? null : q.minRating().doubleValue(), q.featured(), q.inStockOnly(),
                active, q.sort(), q.page(), q.size(), storeId);
    }

    private void validate(ProductRequest r) {
        if (r.originalPrice() != null && r.originalPrice().compareTo(r.price()) < 0) {
            throw new BadRequestException("originalPrice must not be lower than price.");
        }
        categories.findById(r.categoryId()).filter(Category::active)
                .orElseThrow(() -> new BadRequestException("The category does not exist or is inactive."));
    }

    private Map<Long, Category> categoryMap() {
        return categories.findAll().stream().collect(Collectors.toMap(Category::id, Function.identity()));
    }

    private Map<UUID, Store> storeMap() {
        return stores.findAll().stream().collect(Collectors.toMap(Store::id, Function.identity()));
    }
}
