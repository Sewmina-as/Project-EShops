package backend.repository.jdbc;

import backend.model.Cart;
import backend.model.CartLine;
import backend.repository.CartRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * PostgreSQL implementation of {@link CartRepository}. Every change runs in a transaction that first locks the user's
 * cart row ({@code SELECT ... FOR UPDATE}), so two simultaneous requests of the same user are applied one after the
 * other. If the change function throws, the transaction rolls back and nothing is stored.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcCartRepository implements CartRepository {

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public JdbcCartRepository(JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Override
    public Cart get(UUID userId) {
        List<CartLine> lines = jdbc.sql("SELECT product_id, quantity FROM cart_lines WHERE user_id = :u ORDER BY position")
                .param("u", userId).query((rs, i) -> new CartLine(rs.getLong("product_id"), rs.getInt("quantity")))
                .list();
        Instant updatedAt = jdbc.sql("SELECT updated_at FROM carts WHERE user_id = :u").param("u", userId)
                .query((rs, i) -> Sql.instant(rs, "updated_at")).optional().orElse(Instant.EPOCH);
        return new Cart(userId, lines, updatedAt);
    }

    @Override
    public Cart update(UUID userId, UnaryOperator<Cart> change) {
        return tx.execute(status -> {
            jdbc.sql("INSERT INTO carts (user_id, updated_at) VALUES (:u, :now) ON CONFLICT (user_id) DO NOTHING")
                    .param("u", userId).param("now", Sql.ts(Instant.now())).update();
            jdbc.sql("SELECT user_id FROM carts WHERE user_id = :u FOR UPDATE").param("u", userId)
                    .query((rs, i) -> 0).list();

            Cart next = change.apply(get(userId));

            jdbc.sql("DELETE FROM cart_lines WHERE user_id = :u").param("u", userId).update();
            int position = 0;
            for (CartLine line : next.lines()) {
                jdbc.sql("INSERT INTO cart_lines (user_id, product_id, quantity, position) VALUES (:u, :p, :q, :pos)")
                        .param("u", userId).param("p", line.productId()).param("q", line.quantity())
                        .param("pos", position++).update();
            }
            Instant updatedAt = next.updatedAt().equals(Instant.EPOCH) ? Instant.now() : next.updatedAt();
            jdbc.sql("UPDATE carts SET updated_at = :now WHERE user_id = :u")
                    .param("now", Sql.ts(updatedAt)).param("u", userId).update();
            return new Cart(userId, next.lines(), updatedAt);
        });
    }
}
