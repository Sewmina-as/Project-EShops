package backend.repository.jdbc;

import backend.repository.IdempotencyStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link IdempotencyStore}. The claim is one atomic
 * {@code INSERT ... ON CONFLICT DO NOTHING} on the primary key (user, key), so of several simultaneous requests with
 * the same key exactly one is told to proceed. Entries older than 24 hours are replaced.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcIdempotencyStore implements IdempotencyStore {

    private static final Duration RETENTION = Duration.ofHours(24);

    private record Entry(String requestHash, UUID orderId) {
    }

    private final JdbcClient jdbc;

    public JdbcIdempotencyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Result begin(UUID userId, String key, String requestHash, Instant now) {
        for (int attempt = 0; attempt < 3; attempt++) {
            // An expired entry for this key may be reused.
            jdbc.sql("DELETE FROM idempotency_keys WHERE user_id = :u AND idem_key = :k AND created_at < :cutoff")
                    .param("u", userId).param("k", key).param("cutoff", Sql.ts(now.minus(RETENTION))).update();

            int inserted = jdbc.sql("INSERT INTO idempotency_keys (user_id, idem_key, request_hash, order_id, created_at) "
                            + "VALUES (:u, :k, :h, NULL, :now) ON CONFLICT (user_id, idem_key) DO NOTHING")
                    .param("u", userId).param("k", key).param("h", requestHash).param("now", Sql.ts(now)).update();
            if (inserted == 1) {
                return new Result(Outcome.STARTED, null);
            }

            Optional<Entry> existing = jdbc.sql("SELECT request_hash, order_id FROM idempotency_keys "
                            + "WHERE user_id = :u AND idem_key = :k").param("u", userId).param("k", key)
                    .query((rs, i) -> new Entry(rs.getString("request_hash"), Sql.uuid(rs, "order_id"))).optional();
            if (existing.isEmpty()) {
                continue; // released by an abort in the meantime: claim it again
            }
            Entry entry = existing.get();
            if (!entry.requestHash().equals(requestHash)) {
                return new Result(Outcome.MISMATCH, null);
            }
            return entry.orderId() == null
                    ? new Result(Outcome.IN_PROGRESS, null)
                    : new Result(Outcome.REPLAY, entry.orderId());
        }
        return new Result(Outcome.IN_PROGRESS, null);
    }

    @Override
    public void complete(UUID userId, String key, UUID orderId) {
        jdbc.sql("UPDATE idempotency_keys SET order_id = :o WHERE user_id = :u AND idem_key = :k")
                .param("o", orderId).param("u", userId).param("k", key).update();
    }

    @Override
    public void abort(UUID userId, String key) {
        jdbc.sql("DELETE FROM idempotency_keys WHERE user_id = :u AND idem_key = :k AND order_id IS NULL")
                .param("u", userId).param("k", key).update();
    }
}
