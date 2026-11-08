package backend.config;

import backend.security.InMemoryRateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Small shared infrastructure beans.
 *
 * <p>The {@link Clock} is injected wherever "now" matters (token expiry, account lockout,
 * rate limiting) so tests can control time instead of sleeping.
 */
@Configuration
public class InfrastructureConfig {

    /** System UTC clock. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /** Per-IP limiter for the authentication endpoints (settings: {@code app.security.rate-limit.*}). */
    @Bean
    public InMemoryRateLimiter authRateLimiter(AppProperties props, Clock clock) {
        AppProperties.RateLimit rl = props.security().rateLimit();
        return new InMemoryRateLimiter(rl.authRequests(), rl.window(), clock);
    }
}
