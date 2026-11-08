package backend.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Writes one access-log line per request: method, path, status and duration.
 *
 * <p>Only the path is logged, never the query string or body, because those can carry
 * tokens or personal data. Requests slower than {@link #SLOW_REQUEST_MS} are logged at
 * WARN so performance problems are visible without extra tooling. Health probes are skipped.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    /** Threshold above which a request is considered slow. */
    static final long SLOW_REQUEST_MS = 2000;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000;
            int status = response.getStatus();
            if (durationMs >= SLOW_REQUEST_MS) {
                log.warn("SLOW {} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), status, durationMs);
            } else {
                log.info("{} {} -> {} ({} ms)", request.getMethod(), request.getRequestURI(), status, durationMs);
            }
        }
    }
}
