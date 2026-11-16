package backend.repository.jdbc;

import backend.model.WishlistItem;
import backend.repository.WishlistRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link WishlistRepository}. The capacity check and the insert run in one transaction
 * guarded by a per-user advisory lock, so two simultaneous additions cannot both slip past the limit.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcWishlistRepository implements WishlistRepository {

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public JdbcWishlistRepository(JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Override
    public List<WishlistItem> list(UUID userId) {
        return jdbc.sql("SELECT product_id, added_at FROM wishlist_items WHERE user_id = :u "
                        + "ORDER BY added_at DESC, product_id DESC").param("u", userId)
                .query((rs, i) -> new WishlistItem(rs.getLong("product_id"), Sql.instant(rs, "added_at"))).list();
    }

    @Override
    public AddResult add(UUID userId, Long productId, Instant now, int maxItems) {
        return tx.execute(status -> {
            jdbc.sql("SELECT pg_advisory_xact_lock(hashtext(:u))").param("u", userId.toString())
                    .query((rs, i) -> 0).list();
            boolean present = Boolean.TRUE.equals(jdbc
                    .sql("SELECT EXISTS (SELECT 1 FROM wishlist_items WHERE user_id = :u AND product_id = :p)")
                    .param("u", userId).param("p", productId).query(Boolean.class).single());
            if (present) {
                return AddResult.ALREADY_PRESENT;
            }
            long count = jdbc.sql("SELECT count(*) FROM wishlist_items WHERE user_id = :u").param("u", userId)
                    .query(Long.class).single();
            if (count >= maxItems) {
                return AddResult.FULL;
            }
            jdbc.sql("INSERT INTO wishlist_items (user_id, product_id, added_at) VALUES (:u, :p, :at)")
                    .param("u", userId).param("p", productId).param("at", Sql.ts(now)).update();
            return AddResult.ADDED;
        });
    }

    @Override
    public void remove(UUID userId, Long productId) {
        jdbc.sql("DELETE FROM wishlist_items WHERE user_id = :u AND product_id = :p")
                .param("u", userId).param("p", productId).update();
    }
}
