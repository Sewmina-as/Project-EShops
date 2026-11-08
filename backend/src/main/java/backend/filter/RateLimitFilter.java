package backend.filter;

import backend.exception.TooManyRequestsException;
import backend.security.InMemoryRateLimiter;
import backend.security.SecurityAuditLogger;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.time.Duration;

/**
 * Throttles {@code /api/v1/auth/**} per client IP to slow brute-force and credential-stuffing.
 *
 * <p>Runs before Spring Security. Over-limit requests get 429 with a {@code Retry-After} header
 * and the standard problem+json body (rendered through the global exception handler).
 *
 * <p>Note: behind a reverse proxy {@code getRemoteAddr()} is the proxy's address. Configure
 * {@code server.forward-headers-strategy} only when the proxy is trusted, otherwise clients can
 * spoof their IP.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RateLimitFilter extends OncePerRequestFilter {

    private final InMemoryRateLimiter limiter;
    private final HandlerExceptionResolver resolver;
    private final SecurityAuditLogger audit;

    public RateLimitFilter(InMemoryRateLimiter limiter,
                           @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
                           SecurityAuditLogger audit) {
        this.limiter = limiter;
        this.resolver = resolver;
        this.audit = audit;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/auth/") || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ip = request.getRemoteAddr();
        Duration retryAfter = limiter.tryAcquire(ip);
        if (!retryAfter.isZero()) {
            audit.rateLimited(ip, request.getRequestURI());
            response.setHeader("Retry-After", String.valueOf((retryAfter.toMillis() + 999) / 1000));
            if (resolver.resolveException(request, response, null, new TooManyRequestsException()) == null) {
                response.sendError(429);
            }
            return;
        }
        chain.doFilter(request, response);
    }
}
