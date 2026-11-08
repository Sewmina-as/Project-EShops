package backend.service;

import backend.dto.CategoryRequest;
import backend.dto.CategoryResponse;
import backend.exception.BadRequestException;
import backend.exception.ConflictException;
import backend.exception.ResourceNotFoundException;
import backend.model.Category;
import backend.repository.CategoryRepository;
import backend.repository.ProductRepository;
import backend.util.Slugs;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Category reads (public) and management (admin). A category that still has products cannot be
 * deleted (409); move or deactivate the products first.
 */
@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final ProductRepository products;

    public CategoryService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    /** Active categories in menu order with the number of active products in each. */
    public List<CategoryResponse> listPublic() {
        return list(true);
    }

    /** All categories including inactive ones. */
    public List<CategoryResponse> listAll() {
        return list(false);
    }

    private List<CategoryResponse> list(boolean activeOnly) {
        Map<Long, Long> counts = products.countActiveByCategory();
        return categories.findAll().stream()
                .filter(c -> !activeOnly || c.active())
                .sorted(Comparator.comparingInt(Category::displayOrder).thenComparing(Category::name))
                .map(c -> CategoryResponse.from(c, counts.getOrDefault(c.id(), 0L)))
                .toList();
    }

    /** @throws ResourceNotFoundException if no active category has this slug */
    public CategoryResponse getPublicBySlug(String slug) {
        Category c = categories.findBySlug(slug).filter(Category::active)
                .orElseThrow(() -> new ResourceNotFoundException("Category", slug));
        return CategoryResponse.from(c, products.countActiveByCategory().getOrDefault(c.id(), 0L));
    }

    /** @return the id of the active category with this slug, if any */
    public Optional<Long> findActiveIdBySlug(String slug) {
        return categories.findBySlug(slug).filter(Category::active).map(Category::id);
    }

    public CategoryResponse create(CategoryRequest r) {
        Category toStore = build(null, r);
        Category stored = categories.insertIfSlugAbsent(toStore)
                .orElseThrow(() -> new ConflictException("A category with this slug already exists."));
        return CategoryResponse.from(stored, 0);
    }

    public CategoryResponse update(Long id, CategoryRequest r) {
        categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category", id));
        Category updated = build(id, r);
        if (!categories.updateIfSlugFree(updated)) {
            throw new ConflictException("A category with this slug already exists.");
        }
        return CategoryResponse.from(updated, products.countActiveByCategory().getOrDefault(id, 0L));
    }

    public void delete(Long id) {
        categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category", id));
        if (products.existsByCategoryId(id)) {
            throw new ConflictException("The category still contains products; move or remove them first.");
        }
        categories.deleteById(id);
    }

    private static Category build(Long id, CategoryRequest r) {
        String slug = Slugs.slugify(r.slug() != null && !r.slug().isBlank() ? r.slug() : r.name());
        if (slug.isEmpty()) {
            throw new BadRequestException("A slug could not be derived from the name; provide one explicitly.");
        }
        return new Category(id, slug, r.name().trim(), r.imageUrl(),
                r.displayOrder() == null ? 0 : r.displayOrder(), r.active() == null || r.active());
    }
}
