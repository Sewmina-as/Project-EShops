package backend.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Cross-origin (CORS) policy, driven entirely by {@code app.cors.*} properties.
 *
 * <p>The previous hard-coded localhost rule was replaced so each environment can set
 * its own origins. The {@link CorsFilter} runs right after the correlation-id and
 * request-logging filters so rejected CORS requests are still traceable.
 * In Phase 2 the same {@link CorsConfigurationSource} bean is handed to Spring Security.
 */
@Configuration
public class CorsConfig {

    /** Builds the CORS policy shared by the servlet filter (and, later, Spring Security). */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        AppProperties.Cors c = props.cors();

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

    /**
     * Registers the CORS filter with an explicit position in the filter chain.
     * The qualifier is required: Spring MVC's own HandlerMappingIntrospector is also a
     * CorsConfigurationSource, so injection by type alone is ambiguous.
     */
    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilterRegistration(
            @Qualifier("corsConfigurationSource") CorsConfigurationSource source) {
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(new CorsFilter(source));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
