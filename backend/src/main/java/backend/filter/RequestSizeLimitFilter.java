package backend.filter;

import backend.config.AppProperties;
import backend.exception.PayloadTooLargeException;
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

/**
 * Rejects requests whose declared body size exceeds {@code app.limits.max-request-bytes} (default 1 MB) with 413,
 * before any JSON parsing happens. This protects memory and CPU from oversized payloads. The check uses the
 * Content-Length header; requests without one (chunked) are not limited here, so keep the reverse proxy's own body
 * limit (for example nginx {@code client_max_body_size}) switched on in production.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 6)
public class RequestSizeLimitFilter extends OncePerRequestFilter {

    private final long maxBytes;
    private final HandlerExceptionResolver resolver;

    public RequestSizeLimitFilter(AppProperties props,
                                  @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.maxBytes = props.limits().maxRequestBytes();
        this.resolver = resolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > maxBytes) {
            if (resolver.resolveException(request, response, null, new PayloadTooLargeException()) == null) {
                response.sendError(413);
            }
            return;
        }
        chain.doFilter(request, response);
    }
}
