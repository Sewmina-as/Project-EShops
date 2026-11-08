package backend.security;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window request counter keyed by client identifier (the IP address).
 *
 * <p>Good enough for a single instance. With several instances behind a load balancer the
 * counters are not shared, so move this to Redis (or bucket4j) before scaling out.
 */
public class InMemoryRateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long startMillis, int count) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int limit;
    private final long windowMillis;
    private final Clock clock;

    public InMemoryRateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    /**
     * Counts one request for {@code key}.
     *
     * @return {@link Duration#ZERO} if allowed, otherwise how long the caller must wait
     */
    public Duration tryAcquire(String key) {
        long now = clock.millis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(w -> now - w.startMillis() >= windowMillis);
        }
        Window w = windows.compute(key, (k, current) ->
                (current == null || now - current.startMillis() >= windowMillis)
                        ? new Window(now, 1)
                        : new Window(current.startMillis(), current.count() + 1));
        if (w.count() > limit) {
            return Duration.ofMillis(Math.max(1, windowMillis - (now - w.startMillis())));
        }
        return Duration.ZERO;
    }
}
