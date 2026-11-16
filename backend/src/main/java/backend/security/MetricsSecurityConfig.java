package backend.security;

import backend.config.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Separate security chain for the metrics endpoints, so a scraper (Prometheus) can authenticate with plain HTTP Basic
 * instead of a user JWT. It matches only {@code /actuator/prometheus} and {@code /actuator/metrics}; everything else
 * goes to the main chain. With no credentials configured the endpoints are closed completely.
 *
 * <p>Prometheus example: {@code basic_auth: {username: ..., password: ...}} in the scrape job.
 */
@Configuration
public class MetricsSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain metricsSecurityFilterChain(HttpSecurity http, AppProperties props,
                                                          PasswordEncoder passwordEncoder) throws Exception {
        AppProperties.Observability settings = props.observability();
        boolean configured = settings.metricsUsername() != null && !settings.metricsUsername().isBlank()
                && settings.metricsPassword() != null && !settings.metricsPassword().isBlank();

        http.securityMatcher("/actuator/prometheus", "/actuator/metrics", "/actuator/metrics/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (configured) {
            UserDetails scraper = org.springframework.security.core.userdetails.User
                    .withUsername(settings.metricsUsername())
                    .password(passwordEncoder.encode(settings.metricsPassword()))
                    .roles("METRICS")
                    .build();
            http.userDetailsService(new InMemoryUserDetailsManager(scraper))
                    .httpBasic(Customizer.withDefaults())
                    .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("METRICS"));
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
        }
        return http.build();
    }
}
