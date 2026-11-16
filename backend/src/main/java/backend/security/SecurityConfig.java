package backend.security;

import backend.config.AppProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * The API's security policy.
 *
 * <ul>
 *   <li><b>Stateless</b>: no server session; every request carries a JWT bearer token.</li>
 *   <li><b>CSRF disabled</b>: safe because authentication is an Authorization header, not a cookie
 *       the browser attaches automatically. Re-evaluate if tokens ever move into cookies.</li>
 *   <li><b>Default deny</b>: only the URLs listed below are public; everything else needs a valid token.</li>
 *   <li><b>Roles</b>: taken from the token's {@code roles} claim; {@code /api/v1/admin/**} needs ADMIN,
 *       and {@code @PreAuthorize} is enabled for finer rules on individual methods.</li>
 *   <li><b>Uniform errors</b>: 401/403 are rendered by the global exception handler.</li>
 *   <li><b>Headers</b>: Spring Security defaults (nosniff, frame deny, HSTS over HTTPS, no-cache) plus
 *       Referrer-Policy and, in prod, a strict Content-Security-Policy.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    @Order(2) // after the metrics chain, which only matches the metrics endpoints
    public SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            @Qualifier("corsConfigurationSource") CorsConfigurationSource cors,
            JwtDecoder jwtDecoder,
            RestAuthenticationEntryPoint entryPoint,
            RestAccessDeniedHandler accessDeniedHandler,
            AppProperties props) throws Exception {

        http
                .cors(c -> c.configurationSource(cors))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        // Browser preflight requests carry no credentials.
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Public catalog (read only).
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/products", "/api/v1/products/**",
                                "/api/v1/categories", "/api/v1/categories/**",
                                "/api/v1/stores/*",
                                "/api/v1/banners").permitAll()
                        // Public auth endpoints (rate limited by RateLimitFilter).
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/register", "/api/v1/auth/login",
                                "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll()
                        // Public by nature: PayHere's server callback (verified by signature) and newsletter opt-in.
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/payments/payhere/notify",
                                "/api/v1/newsletter/subscribers", "/api/v1/newsletter/confirm",
                                "/api/v1/newsletter/unsubscribe").permitAll()
                        // Reviews are public to read.
                        .requestMatchers(HttpMethod.GET, "/api/v1/products/*/reviews").permitAll()
                        // Health probes for load balancers / containers.
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // Everything else under /actuator (info, ...) is for administrators only.
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        // API docs (the endpoints are switched off entirely in prod).
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        // Store application: any signed-in user (an applicant has no VENDOR role yet).
                        .requestMatchers("/api/v1/vendor/store").authenticated()
                        // Everything else for vendors needs the VENDOR role (services also check the store is ACTIVE).
                        .requestMatchers("/api/v1/vendor/**").hasRole("VENDOR")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .headers(h -> {
                    h.referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER));
                    if (props.security().strictCsp()) {
                        h.contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"));
                    }
                });

        return http.build();
    }

    /** Maps the {@code roles} claim (["ADMIN"]) to Spring authorities (ROLE_ADMIN). */
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    /**
     * Password hashing. The delegating encoder writes hashes as {@code {bcrypt}...}, so the
     * algorithm can be upgraded later without invalidating existing passwords.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
