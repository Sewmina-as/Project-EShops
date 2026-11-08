package backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Strongly-typed binding of the {@code app.*} section of application.yml.
 *
 * <p>Validated at startup: missing or invalid required values (for example a missing or
 * too-short JWT secret) stop the application from booting, which is safer than discovering
 * the problem in production traffic.
 *
 * @param cors       cross-origin rules for the browser frontend
 * @param httpClient default timeouts for outbound HTTP calls
 * @param security   authentication, token and abuse-protection settings (Phase 2)
 * @param catalog    storefront catalog settings (Phase 3)
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Cors cors,
        @Valid @NotNull HttpClient httpClient,
        @Valid @NotNull Security security,
        @Valid @NotNull Catalog catalog) {

    /**
     * CORS settings.
     *
     * @param allowedOrigins   exact origins allowed to call the API (no wildcards when
     *                         credentials are enabled)
     * @param allowedMethods   permitted HTTP methods
     * @param allowedHeaders   request headers the browser may send
     * @param exposedHeaders   response headers readable by browser JavaScript
     * @param allowCredentials whether cookies / auth headers may be sent cross-origin
     * @param maxAge           how long browsers may cache the preflight response
     */
    public record Cors(
            @NotEmpty List<String> allowedOrigins,
            @NotEmpty List<String> allowedMethods,
            @NotEmpty List<String> allowedHeaders,
            List<String> exposedHeaders,
            boolean allowCredentials,
            @NotNull Duration maxAge) {
    }

    /**
     * Outbound HTTP client timeouts.
     *
     * @param connectTimeout max time to establish a TCP connection
     * @param readTimeout    max time to wait for a response once connected
     */
    public record HttpClient(
            @NotNull Duration connectTimeout,
            @NotNull Duration readTimeout) {
    }

    /**
     * Catalog settings.
     *
     * @param currency ISO-4217 code returned with every price (prices are stored without conversion)
     */
    public record Catalog(@NotBlank @Size(min = 3, max = 3) String currency) {
    }

    /**
     * Security settings.
     *
     * @param jwt               access-token / refresh-token settings
     * @param maxFailedAttempts consecutive failed logins before the account is temporarily locked
     * @param lockDuration      how long a locked account stays locked
     * @param strictCsp         send a restrictive Content-Security-Policy header (breaks Swagger UI, so prod only)
     * @param rateLimit         throttling of authentication endpoints
     */
    public record Security(
            @Valid @NotNull Jwt jwt,
            @Min(1) int maxFailedAttempts,
            @NotNull Duration lockDuration,
            boolean strictCsp,
            @Valid @NotNull RateLimit rateLimit) {
    }

    /**
     * JWT settings.
     *
     * @param secret          HMAC signing key, at least 32 characters (256 bits); never commit a real one
     * @param issuer          value of the {@code iss} claim, verified on every request
     * @param accessTokenTtl  lifetime of access tokens (keep short)
     * @param refreshTokenTtl lifetime of refresh tokens
     */
    public record Jwt(
            @NotBlank @Size(min = 32, message = "must be at least 32 characters") String secret,
            @NotBlank String issuer,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl) {
    }

    /**
     * Fixed-window rate limit.
     *
     * @param authRequests max requests per client IP per window on {@code /api/v1/auth/**}
     * @param window       window length
     */
    public record RateLimit(
            @Min(1) int authRequests,
            @NotNull Duration window) {
    }
}
