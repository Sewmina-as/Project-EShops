package backend.config;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests of the production start-up checks. */
class ProductionGuardTest {

    private static AppProperties props(String jwtSecret, String merchantId, String merchantSecret, String origin,
                                       String notifyUrl, String frontendUrl) {
        return new AppProperties(
                new AppProperties.Cors(List.of(origin), List.of("GET"), List.of("Content-Type"), List.of(), false,
                        Duration.ofHours(1)),
                new AppProperties.HttpClient(Duration.ofSeconds(3), Duration.ofSeconds(10)),
                new AppProperties.Security(new AppProperties.Jwt(jwtSecret, "issuer", Duration.ofMinutes(15),
                        Duration.ofDays(7)), 5, Duration.ofMinutes(15), true,
                        new AppProperties.RateLimit(10, Duration.ofMinutes(1))),
                new AppProperties.Catalog("LKR"),
                new AppProperties.Orders(20, 50, new BigDecimal("350"), new BigDecimal("10000"), Duration.ofMinutes(30),
                        60000),
                new AppProperties.Payments(merchantId, merchantSecret, false, "https://shop.example.com/return",
                        "https://shop.example.com/cancel", notifyUrl),
                new AppProperties.Frontend(frontendUrl),
                new AppProperties.Bootstrap("", ""),
                new AppProperties.Observability("", ""),
                new AppProperties.Limits(1_048_576),
                "postgres");
    }

    @Test
    void aProperProductionConfigurationHasNoProblems() {
        AppProperties good = props("Xk9v2LmQ7rT1pZc4Wd8NfB3sHy6JaE0uVgR5oTqKiMn", "1234567", "a-real-merchant-secret",
                "https://shop.example.com", "https://api.example.com/api/v1/payments/payhere/notify",
                "https://shop.example.com");

        assertThat(ProductionGuard.problems(good)).isEmpty();
    }

    @Test
    void productionWithoutADatabaseIsRefused() {
        AppProperties base = props("Xk9v2LmQ7rT1pZc4Wd8NfB3sHy6JaE0uVgR5oTqKiMn", "1234567", "a-real-merchant-secret",
                "https://shop.example.com", "https://api.example.com/notify", "https://shop.example.com");
        AppProperties inMemory = new AppProperties(base.cors(), base.httpClient(), base.security(), base.catalog(),
                base.orders(), base.payments(), base.frontend(), base.bootstrap(), base.observability(),
                base.limits(), "memory");

        assertThat(ProductionGuard.problems(inMemory)).anyMatch(p -> p.contains("app.persistence"));
    }

    @Test
    void developmentValuesAreRefused() {
        AppProperties bad = props("dev-only-secret-do-not-use-in-prod-0123456789abcdef", "1200000",
                "dev-only-payhere-secret-not-real", "https://shop.example.com",
                "https://api.example.com/api/v1/payments/payhere/notify", "https://shop.example.com");

        assertThat(ProductionGuard.problems(bad)).hasSize(3)
                .anyMatch(p -> p.contains("jwt.secret"))
                .anyMatch(p -> p.contains("merchant-secret"))
                .anyMatch(p -> p.contains("merchant-id"));
    }

    @Test
    void plainHttpLocalhostAndWildcardOriginsAreRefused() {
        AppProperties bad = props("Xk9v2LmQ7rT1pZc4Wd8NfB3sHy6JaE0uVgR5oTqKiMn", "1234567", "a-real-merchant-secret",
                "http://localhost:3000", "http://api.example.com/notify", "http://shop.example.com");

        assertThat(ProductionGuard.problems(bad))
                .anyMatch(p -> p.contains("allowed-origins"))
                .anyMatch(p -> p.contains("notify-url"))
                .anyMatch(p -> p.contains("frontend.base-url"));

        AppProperties wildcard = props("Xk9v2LmQ7rT1pZc4Wd8NfB3sHy6JaE0uVgR5oTqKiMn", "1234567", "a-real-merchant-secret",
                "*", "https://api.example.com/notify", "https://shop.example.com");
        assertThat(ProductionGuard.problems(wildcard)).anyMatch(p -> p.contains("allowed-origins"));
    }
}
