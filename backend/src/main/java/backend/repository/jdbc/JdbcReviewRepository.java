package backend.repository.jdbc;

import backend.model.Review;
import backend.repository.PageResult;
import backend.repository.ReviewRepository;
import backend.repository.ReviewSort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link ReviewRepository}. One review per (user, product) is a UNIQUE constraint;
 * {@link #insertIfAbsent} uses ON CONFLICT DO NOTHING so a duplicate is reported without raising an error (which
 * would otherwise abort an enclosing transaction).
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcReviewRepository implements ReviewRepository {

    private static final String COLUMNS =
            "id, product_id, user_id, author_name, rating, title, comment, created_at, updated_at";

    private static final RowMapper<Review> MAPPER = (rs, i) -> new Review(Sql.uuid(rs, "id"), rs.getLong("product_id"),
            Sql.uuid(rs, "user_id"), rs.getString("author_name"), rs.getInt("rating"), rs.getString("title"),
            rs.getString("comment"), Sql.instant(rs, "created_at"), Sql.instant(rs, "updated_at"));

    private final JdbcClient jdbc;

    public JdbcReviewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Review> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM reviews WHERE id = :id").param("id", id).query(MAPPER).optional();
    }

    @Override
    public PageResult<Review> findByProduct(Long productId, ReviewSort sort, int page, int size) {
        String order = switch (sort == null ? ReviewSort.NEWEST : sort) {
            case NEWEST -> "created_at DESC, id DESC";
            case RATING_DESC -> "rating DESC, created_at DESC, id DESC";
            case RATING_ASC -> "rating ASC, created_at DESC, id DESC";
        };
        long total = jdbc.sql("SELECT count(*) FROM reviews WHERE product_id = :p").param("p", productId)
                .query(Long.class).single();
        return new PageResult<>(jdbc.sql("SELECT " + COLUMNS + " FROM reviews WHERE product_id = :p ORDER BY " + order
                        + " LIMIT :limit OFFSET :offset").param("p", productId).param("limit", size)
                .param("offset", (long) page * size).query(MAPPER).list(), total);
    }

    @Override
    public PageResult<Review> findByUser(UUID userId, int page, int size) {
        long total = jdbc.sql("SELECT count(*) FROM reviews WHERE user_id = :u").param("u", userId)
                .query(Long.class).single();
        return new PageResult<>(jdbc.sql("SELECT " + COLUMNS + " FROM reviews WHERE user_id = :u "
                        + "ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset").param("u", userId)
                .param("limit", size).param("offset", (long) page * size).query(MAPPER).list(), total);
    }

    @Override
    public boolean insertIfAbsent(Review r) {
        return jdbc.sql("INSERT INTO reviews (" + COLUMNS + ") VALUES (:id, :product, :user, :author, :rating, :title, "
                        + ":comment, :created, :updated) ON CONFLICT (user_id, product_id) DO NOTHING")
                .param("id", r.id()).param("product", r.productId()).param("user", r.userId())
                .param("author", r.authorName()).param("rating", r.rating()).param("title", r.title())
                .param("comment", r.comment()).param("created", Sql.ts(r.createdAt()))
                .param("updated", Sql.ts(r.updatedAt())).update() == 1;
    }

    @Override
    public boolean replaceIfUnchanged(Review expected, Review updated) {
        // The expected state was read from this table, so its update time and rating identify the version we saw.
        return jdbc.sql("UPDATE reviews SET rating = :rating, title = :title, comment = :comment, updated_at = :updated "
                        + "WHERE id = :id AND updated_at = :expectedUpdated AND rating = :expectedRating")
                .param("rating", updated.rating()).param("title", updated.title()).param("comment", updated.comment())
                .param("updated", Sql.ts(updated.updatedAt())).param("id", expected.id())
                .param("expectedUpdated", Sql.ts(expected.updatedAt())).param("expectedRating", expected.rating())
                .update() == 1;
    }

    @Override
    public Optional<Review> deleteById(UUID id) {
        return jdbc.sql("DELETE FROM reviews WHERE id = :id RETURNING " + COLUMNS).param("id", id)
                .query(MAPPER).optional();
    }
}
