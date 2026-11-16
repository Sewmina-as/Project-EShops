package backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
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
 * @param orders     cart, pricing and order settings (Phase 4)
 * @param payments   PayHere payment gateway settings (Phase 5)
 * @param frontend   storefront details used in emails (Phase 5)
 * @param bootstrap  optional first-admin creation (Phase 5)
 * @param observability protection of the metrics endpoint (Phase 7)
 * @param limits     request size limits (Phase 7)
 * @param persistence where data lives: {@code memory} (default, lost on restart) or {@code postgres} (Phase 8; set by the
 *                    {@code postgres} profile)
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Cors cors,
        @Valid @NotNull HttpClient httpClient,
        @Valid @NotNull Security security,
        @Valid @NotNull Catalog catalog,
        @Valid @NotNull Orders orders,
        @Valid @NotNull Payments payments,
        @Valid @NotNull Frontend frontend,
        @Valid @NotNull Bootstrap bootstrap,
        @Valid @NotNull Observability observability,
        @Valid @NotNull Limits limits,
        @NotBlank String persistence) {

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
     * Cart and order settings.
     *
     * @param maxLineQuantity       max units of one product in a cart
     * @param maxCartLines          max different products in a cart
     * @param shippingFee           flat shipping fee added below the free-shipping threshold
     * @param freeShippingThreshold subtotal from which shipping is free
     * @param unpaidOrderTtl        how long a PENDING_PAYMENT order keeps its reserved stock before auto-cancel
     * @param expiryCheckMillis     how often the expiry job runs (milliseconds)
     */
    public record Orders(
            @Min(1) @Max(100) int maxLineQuantity,
            @Min(1) @Max(200) int maxCartLines,
            @NotNull @DecimalMin("0") BigDecimal shippingFee,
            @NotNull @DecimalMin("0") BigDecimal freeShippingThreshold,
            @NotNull Duration unpaidOrderTtl,
            @Min(1000) long expiryCheckMillis) {
    }

    /**
     * PayHere settings. Merchant id and secret come from the PayHere dashboard (sandbox and live differ).
     * They are required outside dev, so a missing value stops startup.
     *
     * @param merchantId     PayHere merchant id
     * @param merchantSecret PayHere merchant secret; signs payments and verifies notifications; never expose it
     * @param sandbox        true = sandbox.payhere.lk, false = live
     * @param returnUrl      storefront page the customer returns to after paying
     * @param cancelUrl      storefront page the customer returns to after cancelling
     * @param notifyUrl      PUBLIC url of {@code /api/v1/payments/payhere/notify} that PayHere calls (use a tunnel such as ngrok locally)
     */
    public record Payments(
            @NotBlank String merchantId,
            @NotBlank String merchantSecret,
            boolean sandbox,
            @NotBlank String returnUrl,
            @NotBlank String cancelUrl,
            @NotBlank String notifyUrl) {
    }

    /**
     * Storefront details.
     *
     * @param baseUrl origin of the Next.js site, used to build links in emails (no trailing slash)
     */
    public record Frontend(@NotBlank String baseUrl) {
    }

    /**
     * Optional creation of the first administrator at startup (only if no ADMIN exists yet).
     * Leave both blank to disable. Change the password immediately after the first login.
     *
     * @param adminEmail    email of the first admin
     * @param adminPassword initial password (at least 10 characters)
     */
    public record Bootstrap(String adminEmail, String adminPassword) {
    }

    /**
     * Credentials a metrics scraper (Prometheus) must present with HTTP Basic to read {@code /actuator/prometheus}
     * and {@code /actuator/metrics}. If either value is blank the metrics endpoints are closed completely.
     *
     * @param metricsUsername scraper user name
     * @param metricsPassword scraper password (use a long random value)
     */
    public record Observability(String metricsUsername, String metricsPassword) {
    }

    /**
     * Request size limits.
     *
     * @param maxRequestBytes largest accepted request body (checked from Content-Length); bigger requests get 413
     */
    public record Limits(@Min(1024) long maxRequestBytes) {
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
