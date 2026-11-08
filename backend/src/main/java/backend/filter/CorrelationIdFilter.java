package backend.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Assigns every request a correlation id so one user action can be traced across
 * log lines, error responses and (later) downstream services.
 *
 * <p>If the caller sends a well-formed {@code X-Correlation-Id} it is reused; anything
 * else is replaced by a fresh UUID. Validating the inbound value prevents log injection
 * (newlines / control characters in headers). The id is stored in the SLF4J MDC, echoed
 * in the response header, and included as {@code traceId} in error bodies.
 *
 * <p>Runs first in the chain so every later filter and handler can see the id.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    /** HTTP header carrying the correlation id in both directions. */
    public static final String HEADER = "X-Correlation-Id";

    /** MDC key used by the log pattern and the error handler. */
    public static final String MDC_KEY = "correlationId";

    /** Accepts only 8-64 chars of letters, digits, '-' and '_'. */
    private static final Pattern VALID_ID = Pattern.compile("^[A-Za-z0-9_-]{8,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String correlationId = (incoming != null && VALID_ID.matcher(incoming).matches())
                ? incoming
                : UUID.randomUUID().toString();

        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            // Threads are pooled: always clear, or the id leaks into the next request.
            MDC.remove(MDC_KEY);
        }
    }
}
