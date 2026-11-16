package backend.repository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Temporary in-memory idempotency store. Entries expire after 24 hours. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryIdempotencyStore implements IdempotencyStore {

    private static final Duration RETENTION = Duration.ofHours(24);

    private record Entry(String requestHash, UUID orderId, Instant createdAt) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    private static String id(UUID userId, String key) {
        return userId + ":" + key;
    }

    @Override
    public Result begin(UUID userId, String key, String requestHash, Instant now) {
        Result[] result = new Result[1];
        entries.compute(id(userId, key), (k, existing) -> {
            if (existing == null || existing.createdAt().plus(RETENTION).isBefore(now)) {
                result[0] = new Result(Outcome.STARTED, null);
                return new Entry(requestHash, null, now);
            }
            if (!existing.requestHash().equals(requestHash)) {
                result[0] = new Result(Outcome.MISMATCH, null);
            } else if (existing.orderId() == null) {
                result[0] = new Result(Outcome.IN_PROGRESS, null);
            } else {
                result[0] = new Result(Outcome.REPLAY, existing.orderId());
            }
            return existing;
        });
        return result[0];
    }

    @Override
    public void complete(UUID userId, String key, UUID orderId) {
        entries.computeIfPresent(id(userId, key), (k, e) -> new Entry(e.requestHash(), orderId, e.createdAt()));
    }

    @Override
    public void abort(UUID userId, String key) {
        entries.computeIfPresent(id(userId, key), (k, e) -> e.orderId() == null ? null : e);
    }
}
