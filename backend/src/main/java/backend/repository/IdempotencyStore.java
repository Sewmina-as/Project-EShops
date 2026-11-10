package backend.repository;

import java.time.Instant;
import java.util.UUID;

/**
 * Remembers which order a client-supplied {@code Idempotency-Key} produced, so a retried request
 * (network timeout, double click) returns the original order instead of creating a second one.
 *
 * <p>Keys are scoped per user, remembered for 24 hours, and bound to a hash of the request so
 * reusing a key for a different request is detected. SQL equivalent: a table with a unique
 * constraint on (user_id, key).
 */
public interface IdempotencyStore {

    /** What {@link #begin} found. */
    enum Outcome {
        /** First time: the caller owns the key and must call complete or abort. */
        STARTED,
        /** Another request with this key is running right now. */
        IN_PROGRESS,
        /** The key was used before with the same request; {@code orderId} is the original order. */
        REPLAY,
        /** The key was used before with a different request. */
        MISMATCH
    }

    /** Result of {@link #begin}; {@code orderId} is set only for REPLAY. */
    record Result(Outcome outcome, UUID orderId) {
    }

    /** Atomically claims the key or reports its state. */
    Result begin(UUID userId, String key, String requestHash, Instant now);

    /** Records the order created for a claimed key. */
    void complete(UUID userId, String key, UUID orderId);

    /** Releases a claimed key after a failure so the client can retry. */
    void abort(UUID userId, String key);
}
