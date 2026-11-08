package backend.security;

import backend.exception.ApiException;
import backend.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

/**
 * Called when an authenticated user lacks the required role (URL-level rules). Produces the
 * standard 403 problem+json body via the {@link HandlerExceptionResolver}.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final HandlerExceptionResolver resolver;

    public RestAccessDeniedHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        var resolved = resolver.resolveException(request, response, null,
                new ApiException(ErrorCode.FORBIDDEN, "You do not have permission to perform this action."));
        if (resolved == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }
}
