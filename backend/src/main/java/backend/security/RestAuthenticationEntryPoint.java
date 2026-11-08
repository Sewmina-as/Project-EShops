package backend.security;

import backend.exception.ApiException;
import backend.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

/**
 * Called by Spring Security when an unauthenticated (or badly authenticated) request hits a
 * protected URL. Security filters run before Spring MVC, so the global exception advice would
 * not see this error; delegating to the {@link HandlerExceptionResolver} makes the 401 body
 * identical to every other error (problem+json with code and traceId).
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final HandlerExceptionResolver resolver;

    public RestAuthenticationEntryPoint(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        var resolved = resolver.resolveException(request, response, null,
                new ApiException(ErrorCode.UNAUTHORIZED, "Authentication is required to access this resource."));
        if (resolved == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
        }
    }
}
