package backend.repository;

import backend.model.Category;

import java.util.List;
import java.util.Optional;

/** Storage abstraction for categories. The slug must be unique (a UNIQUE constraint in SQL). */
public interface CategoryRepository {

    List<Category> findAll();

    Optional<Category> findById(Long id);

    Optional<Category> findBySlug(String slug);

    /** Atomically inserts unless the slug is taken. @return the stored category, or empty if the slug exists */
    Optional<Category> insertIfSlugAbsent(Category category);

    /** Replaces a category unless another category already uses the slug. @return false on slug clash or unknown id */
    boolean updateIfSlugFree(Category category);

    /** @return true if a category was removed */
    boolean deleteById(Long id);
}
