package backend.repository.jdbc;

import backend.model.Product;
import backend.repository.PageResult;
import backend.repository.ProductRepository;
import backend.repository.ProductSearchQuery;
import backend.repository.ProductSort;
import backend.repository.StockShortfall;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link ProductRepository}.
 *
 * <p>Stock is protected two ways: every reservation is {@code UPDATE ... WHERE stock >= quantity} (the database
 * decides atomically, so two buyers of the last unit cannot both succeed) and the table has {@code CHECK (stock >= 0)}.
 * Rating statistics are updated by one UPDATE statement computed from the row's current values.
 * {@link #update} deliberately leaves sales and review figures alone.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcProductRepository implements ProductRepository {

    private static final String COLUMNS = "id, name, description, brand, price, original_price, category_id, image_url, "
            + "rating, review_count, stock, sold_count, featured, active, created_at, updated_at, store_id";

    private static final RowMapper<Product> MAPPER = (rs, i) -> new Product(rs.getLong("id"), rs.getString("name"),
            rs.getString("description"), rs.getString("brand"), rs.getBigDecimal("price"),
            rs.getBigDecimal("original_price"), rs.getLong("category_id"), rs.getString("image_url"),
            rs.getDouble("rating"), rs.getInt("review_count"), rs.getInt("stock"), rs.getInt("sold_count"),
            rs.getBoolean("featured"), rs.getBoolean("active"), Sql.instant(rs, "created_at"),
            Sql.instant(rs, "updated_at"), Sql.uuid(rs, "store_id"));

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public JdbcProductRepository(JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ queries

    @Override
    public PageResult<Product> search(ProductSearchQuery q) {
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        Map<String, Object> params = new HashMap<>();
        if (q.active() != null) {
            where.append(" AND active = :active");
            params.put("active", q.active());
        }
        if (q.categoryId() != null) {
            where.append(" AND category_id = :category");
            params.put("category", q.categoryId());
        }
        if (q.storeId() != null) {
            where.append(" AND store_id = :store");
            params.put("store", q.storeId());
        }
        if (q.minPrice() != null) {
            where.append(" AND price >= :minPrice");
            params.put("minPrice", q.minPrice());
        }
        if (q.maxPrice() != null) {
            where.append(" AND price <= :maxPrice");
            params.put("maxPrice", q.maxPrice());
        }
        if (q.minRating() != null) {
            where.append(" AND rating >= :minRating");
            params.put("minRating", q.minRating());
        }
        if (q.featured() != null) {
            where.append(" AND featured = :featured");
            params.put("featured", q.featured());
        }
        if (q.inStockOnly()) {
            where.append(" AND stock > 0");
        }
        if (q.q() != null) {
            int n = 0;
            for (String term : q.q().toLowerCase(Locale.ROOT).trim().split("\\s+")) {
                if (term.isEmpty()) {
                    continue;
                }
                String name = "term" + n++;
                where.append(" AND lower(name || ' ' || coalesce(brand, '') || ' ' || coalesce(description, '')) LIKE :")
                        .append(name).append(" ESCAPE '\\'");
                params.put(name, "%" + Sql.escapeLike(term) + "%");
            }
        }

        long total = jdbc.sql("SELECT count(*) FROM products" + where).params(params).query(Long.class).single();
        Map<String, Object> pageParams = new HashMap<>(params);
        pageParams.put("limit", q.size());
        pageParams.put("offset", (long) q.page() * q.size());
        List<Product> items = jdbc.sql("SELECT " + COLUMNS + " FROM products" + where + " ORDER BY "
                        + orderBy(q.sort()) + " LIMIT :limit OFFSET :offset")
                .params(pageParams).query(MAPPER).list();
        return new PageResult<>(items, total);
    }

    private static String orderBy(ProductSort sort) {
        return switch (sort == null ? ProductSort.NEWEST : sort) {
            case NEWEST -> "created_at DESC, id DESC";
            case PRICE_ASC -> "price ASC, id ASC";
            case PRICE_DESC -> "price DESC, id ASC";
            case RATING -> "rating DESC, review_count DESC, id ASC";
            case POPULAR -> "sold_count DESC, id ASC";
            case NAME_ASC -> "lower(name) ASC, id ASC";
        };
    }

    @Override
    public Optional<Product> findById(Long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM products WHERE id = :id").param("id", id).query(MAPPER).optional();
    }

    @Override
    public boolean existsByCategoryId(Long categoryId) {
        return Boolean.TRUE.equals(jdbc.sql("SELECT EXISTS (SELECT 1 FROM products WHERE category_id = :c)")
                .param("c", categoryId).query(Boolean.class).single());
    }

    @Override
    public Map<Long, Long> countActiveByCategory() {
        Map<Long, Long> counts = new HashMap<>();
        jdbc.sql("SELECT category_id, count(*) AS n FROM products WHERE active = true GROUP BY category_id")
                .query((rs, i) -> {
                    counts.put(rs.getLong("category_id"), rs.getLong("n"));
                    return 0;
                }).list();
        return counts;
    }

    // ------------------------------------------------------------------ writes

    @Override
    public Product insert(Product p) {
        Long id = jdbc.sql("INSERT INTO products (name, description, brand, price, original_price, category_id, "
                        + "image_url, rating, review_count, stock, sold_count, featured, active, created_at, updated_at, "
                        + "store_id) VALUES (:name, :description, :brand, :price, :original, :category, :image, :rating, "
                        + ":reviews, :stock, :sold, :featured, :active, :created, :updated, :store) RETURNING id")
                .param("name", p.name()).param("description", p.description()).param("brand", p.brand())
                .param("price", p.price()).param("original", p.originalPrice()).param("category", p.categoryId())
                .param("image", p.imageUrl()).param("rating", p.rating()).param("reviews", p.reviewCount())
                .param("stock", p.stock()).param("sold", p.soldCount()).param("featured", p.featured())
                .param("active", p.active()).param("created", Sql.ts(p.createdAt()))
                .param("updated", Sql.ts(p.updatedAt())).param("store", p.storeId())
                .query(Long.class).single();
        return p.withId(id);
    }

    /** Replaces the editable fields. Rating, review count, sold count, creation time and seller are never touched. */
    @Override
    public boolean update(Product p) {
        return jdbc.sql("UPDATE products SET name = :name, description = :description, brand = :brand, "
                        + "price = :price, original_price = :original, category_id = :category, image_url = :image, "
                        + "stock = :stock, featured = :featured, active = :active, updated_at = :updated WHERE id = :id")
                .param("name", p.name()).param("description", p.description()).param("brand", p.brand())
                .param("price", p.price()).param("original", p.originalPrice()).param("category", p.categoryId())
                .param("image", p.imageUrl()).param("stock", p.stock()).param("featured", p.featured())
                .param("active", p.active()).param("updated", Sql.ts(p.updatedAt())).param("id", p.id())
                .update() == 1;
    }

    @Override
    public boolean setActive(Long id, boolean active, Instant now) {
        return jdbc.sql("UPDATE products SET active = :active, updated_at = :now WHERE id = :id")
                .param("active", active).param("now", Sql.ts(now)).param("id", id).update() == 1;
    }

    @Override
    public int deactivateByStore(UUID storeId, Instant now) {
        return jdbc.sql("UPDATE products SET active = false, updated_at = :now WHERE store_id = :store AND active = true")
                .param("now", Sql.ts(now)).param("store", storeId).update();
    }

    // ------------------------------------------------------------------ stock

    /**
     * All-or-nothing reservation. Each product is decremented by a conditional UPDATE in id order (avoids deadlocks);
     * if any product cannot be reserved, the ones already reserved are given back <em>inside the same transaction</em>,
     * so nobody ever observes a partial reservation and no exception is needed to roll back.
     */
    @Override
    public List<StockShortfall> reserveStock(Map<Long, Integer> quantities) {
        Map<Long, Integer> ordered = new TreeMap<>(quantities);
        return tx.execute(status -> {
            List<Long> reserved = new ArrayList<>();
            List<Long> failed = new ArrayList<>();
            for (Map.Entry<Long, Integer> e : ordered.entrySet()) {
                int rows = jdbc.sql("UPDATE products SET stock = stock - :q, sold_count = sold_count + :q "
                                + "WHERE id = :id AND active = true AND stock >= :q")
                        .param("q", e.getValue()).param("id", e.getKey()).update();
                (rows == 1 ? reserved : failed).add(e.getKey());
            }
            if (failed.isEmpty()) {
                return List.<StockShortfall>of();
            }
            for (Long id : reserved) {
                give(id, ordered.get(id));
            }
            List<StockShortfall> shortfalls = new ArrayList<>();
            for (Long id : failed) {
                shortfalls.add(new StockShortfall(id, ordered.get(id), available(id)));
            }
            return shortfalls;
        });
    }

    @Override
    public void releaseStock(Map<Long, Integer> quantities) {
        Map<Long, Integer> ordered = new TreeMap<>(quantities);
        tx.executeWithoutResult(status -> ordered.forEach(this::give));
    }

    private void give(Long productId, Integer quantity) {
        jdbc.sql("UPDATE products SET stock = stock + :q, sold_count = GREATEST(sold_count - :q, 0) WHERE id = :id")
                .param("q", quantity).param("id", productId).update();
    }

    private int available(Long productId) {
        return jdbc.sql("SELECT CASE WHEN active THEN stock ELSE 0 END FROM products WHERE id = :id")
                .param("id", productId).query(Integer.class).optional().orElse(0);
    }

    // ------------------------------------------------------------------ reviews

    /** Single statement: the new average comes from the row's current sum, so concurrent reviews cannot lose updates. */
    @Override
    public void applyReviewChange(Long productId, int countDelta, double ratingSumDelta) {
        jdbc.sql("UPDATE products SET "
                        + "rating = CASE WHEN review_count + :dc <= 0 THEN 0 ELSE LEAST(5.0, GREATEST(0.0, ROUND("
                        + "CAST((rating * review_count + :ds) / (review_count + :dc) AS numeric), 2))) END, "
                        + "review_count = GREATEST(0, review_count + :dc) WHERE id = :id")
                .param("dc", countDelta).param("ds", ratingSumDelta).param("id", productId).update();
    }
}
