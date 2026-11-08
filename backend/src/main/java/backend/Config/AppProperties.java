package backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Strongly-typed binding of the {@code app.*} section of application.yml.
 *
 * <p>Validated at startup: missing or empty required values stop the application
 * from booting, which is safer than discovering the problem in production traffic.
 *
 * @param cors       cross-origin rules for the browser frontend
 * @param httpClient default timeouts for outbound HTTP calls
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Cors cors,
        @Valid @NotNull HttpClient httpClient) {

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
}
