package backend.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for {@link InMemoryRateLimiter} using a controllable clock. */
class InMemoryRateLimiterTest {

    /** Clock whose time can be moved by the test. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void allowsUpToLimitThenBlocks() {
        MutableClock clock = new MutableClock();
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(3, Duration.ofMinutes(1), clock);

        assertThat(limiter.tryAcquire("1.1.1.1")).isEqualTo(Duration.ZERO);
        assertThat(limiter.tryAcquire("1.1.1.1")).isEqualTo(Duration.ZERO);
        assertThat(limiter.tryAcquire("1.1.1.1")).isEqualTo(Duration.ZERO);
        assertThat(limiter.tryAcquire("1.1.1.1")).isGreaterThan(Duration.ZERO);
    }

    @Test
    void keysAreIndependent() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(1, Duration.ofMinutes(1), new MutableClock());

        assertThat(limiter.tryAcquire("a")).isEqualTo(Duration.ZERO);
        assertThat(limiter.tryAcquire("b")).isEqualTo(Duration.ZERO);
        assertThat(limiter.tryAcquire("a")).isGreaterThan(Duration.ZERO);
    }

    @Test
    void windowResetsAfterItExpires() {
        MutableClock clock = new MutableClock();
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(1, Duration.ofMinutes(1), clock);

        limiter.tryAcquire("a");
        assertThat(limiter.tryAcquire("a")).isGreaterThan(Duration.ZERO);

        clock.advance(Duration.ofMinutes(1));
        assertThat(limiter.tryAcquire("a")).isEqualTo(Duration.ZERO);
    }
}
