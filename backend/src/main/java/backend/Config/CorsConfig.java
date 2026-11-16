package backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Cross-origin (CORS) policy, driven entirely by {@code app.cors.*} properties.
 *
 * <p>Since Phase 2 the policy is applied by Spring Security's filter chain (see
 * {@code SecurityConfig}), which answers browser preflight requests before authentication.
 * The standalone CorsFilter registration from Phase 1 was therefore removed. Consumers
 * must inject this bean by name ({@code @Qualifier("corsConfigurationSource")}) because
 * Spring MVC registers another {@link CorsConfigurationSource}.
 */
@Configuration
public class CorsConfig {

    /** Builds the CORS policy for all paths. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        AppProperties.Cors c = props.cors();
        if (c.allowCredentials() && c.allowedOrigins().contains("*")) {
            throw new IllegalStateException(
                    "app.cors: a wildcard origin cannot be combined with allow-credentials; list exact origins.");
        }

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(c.allowedOrigins());
        config.setAllowedMethods(c.allowedMethods());
        config.setAllowedHeaders(c.allowedHeaders());
        config.setExposedHeaders(c.exposedHeaders());
        config.setAllowCredentials(c.allowCredentials());
        config.setMaxAge(c.maxAge());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
