package backend.repository.jdbc;

import backend.model.Category;
import backend.repository.CategoryRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** PostgreSQL implementation of {@link CategoryRepository}; the slug is protected by a UNIQUE constraint. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcCategoryRepository implements CategoryRepository {

    private static final String COLUMNS = "id, slug, name, image_url, display_order, active";

    private static final RowMapper<Category> MAPPER = (rs, i) -> new Category(rs.getLong("id"), rs.getString("slug"),
            rs.getString("name"), rs.getString("image_url"), rs.getInt("display_order"), rs.getBoolean("active"));

    private final JdbcClient jdbc;

    public JdbcCategoryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Category> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM categories ORDER BY id").query(MAPPER).list();
    }

    @Override
    public Optional<Category> findById(Long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM categories WHERE id = :id").param("id", id).query(MAPPER).optional();
    }

    @Override
    public Optional<Category> findBySlug(String slug) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM categories WHERE slug = :slug").param("slug", slug)
                .query(MAPPER).optional();
    }

    @Override
    public Optional<Category> insertIfSlugAbsent(Category c) {
        return jdbc.sql("INSERT INTO categories (slug, name, image_url, display_order, active) "
                        + "VALUES (:slug, :name, :image, :ord, :active) ON CONFLICT (slug) DO NOTHING RETURNING id")
                .param("slug", c.slug()).param("name", c.name()).param("image", c.imageUrl())
                .param("ord", c.displayOrder()).param("active", c.active())
                .query(Long.class).optional().map(c::withId);
    }

    @Override
    public boolean updateIfSlugFree(Category c) {
        try {
            return jdbc.sql("UPDATE categories SET slug = :slug, name = :name, image_url = :image, "
                            + "display_order = :ord, active = :active WHERE id = :id")
                    .param("slug", c.slug()).param("name", c.name()).param("image", c.imageUrl())
                    .param("ord", c.displayOrder()).param("active", c.active()).param("id", c.id()).update() == 1;
        } catch (DuplicateKeyException e) {
            return false; // another category already uses the slug
        }
    }

    @Override
    public boolean deleteById(Long id) {
        return jdbc.sql("DELETE FROM categories WHERE id = :id").param("id", id).update() == 1;
    }
}
