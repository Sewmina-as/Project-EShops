package backend.exception;

import backend.filter.CorrelationIdFilter;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Single place where every exception becomes an HTTP response.
 *
 * <p>All errors use RFC 7807 {@code application/problem+json} with these extra members:
 * <ul>
 *   <li>{@code code}      - stable {@link ErrorCode} name</li>
 *   <li>{@code traceId}   - correlation id (same value as the X-Correlation-Id header and the logs)</li>
 *   <li>{@code timestamp} - ISO-8601 instant</li>
 *   <li>{@code errors}    - list of {@link FieldIssue} for validation failures</li>
 * </ul>
 *
 * <p>Extending {@link ResponseEntityExceptionHandler} gives correct handling of Spring MVC's
 * own exceptions (404 no handler, 405, 415, malformed JSON, missing parameters, type mismatch,
 * async timeout); we only enrich their bodies. Unexpected exceptions return a generic 500 and
 * the details go to the log only.
 *
 * <p>Security exceptions thrown inside controllers (e.g. {@code @PreAuthorize} failures) are mapped
 * here to 401/403; exceptions raised in the security filter chain or rate-limit filter are routed
 * to this class through a {@code HandlerExceptionResolver} so the body format is identical.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ------------------------------------------------------------------ our own exceptions

    /** Business exceptions thrown deliberately by services. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApiException(ApiException ex, WebRequest request) {
        ErrorCode code = ex.getErrorCode();
        if (code.getStatus().is5xxServerError()) {
            log.error("API exception code={} message={}", code, ex.getMessage(), ex);
        } else {
            log.warn("API exception code={} message={}", code, ex.getMessage());
        }
        return problem(code, ex.getMessage(), null, request);
    }

    /** Bean Validation failures raised outside the web layer (e.g. {@code @Validated} services). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        List<FieldIssue> issues = new ArrayList<>();
        ex.getConstraintViolations().forEach(v ->
                issues.add(new FieldIssue(v.getPropertyPath().toString(), v.getMessage())));
        log.warn("Constraint violation count={}", issues.size());
        return problem(ErrorCode.VALIDATION_FAILED, "Request validation failed", issues, request);
    }

    // ------------------------------------------------------------------ security

    /** Method-security denial (authenticated but not allowed) -> 403. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        log.warn("Access denied: {}", ex.getMessage());
        return problem(ErrorCode.FORBIDDEN, "You do not have permission to perform this action.", null, request);
    }

    /** Authentication failure surfacing inside a controller -> 401. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
        log.warn("Authentication failure: {}", ex.getClass().getSimpleName());
        return problem(ErrorCode.UNAUTHORIZED, "Authentication is required to access this resource.", null, request);
    }

    // ------------------------------------------------------------------ outbound call failures

    /** Network-level failure calling an upstream: timeout -> 504, anything else -> 503. */
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Object> handleUpstreamIo(ResourceAccessException ex, WebRequest request) {
        boolean timeout = isTimeout(ex);
        ErrorCode code = timeout ? ErrorCode.UPSTREAM_TIMEOUT : ErrorCode.SERVICE_UNAVAILABLE;
        log.error("Upstream I/O failure timeout={}", timeout, ex);
        return problem(code, timeout
                ? "A dependent service took too long to respond."
                : "A dependent service is currently unavailable.", null, request);
    }

    /** Upstream answered with an error status. The upstream body is never forwarded. */
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<Object> handleUpstreamResponse(RestClientResponseException ex, WebRequest request) {
        log.error("Upstream returned status={}", ex.getStatusCode().value(), ex);
        return problem(ErrorCode.UPSTREAM_ERROR, "A dependent service returned an error.", null, request);
    }

    // ------------------------------------------------------------------ catch-all

    /** Last line of defence: log everything, tell the client nothing internal. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unhandled exception", ex);
        return problem(ErrorCode.INTERNAL_ERROR,
                "An unexpected error occurred. Please quote the traceId if you contact support.", null, request);
    }

    // ------------------------------------------------------------------ Spring MVC overrides

    /** {@code @Valid @RequestBody} failures -> 400 with per-field issues. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldIssue> issues = new ArrayList<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> issues.add(new FieldIssue(fe.getField(), fe.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors()
                .forEach(ge -> issues.add(new FieldIssue(ge.getObjectName(), ge.getDefaultMessage())));
        return problem(ErrorCode.VALIDATION_FAILED, "Request validation failed", issues, request);
    }

    /** Constraint annotations on controller parameters ({@code @Positive Long id}, ...) -> 400. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldIssue> issues = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            String name = result.getMethodParameter().getParameterName();
            String field = name != null ? name : "parameter";
            result.getResolvableErrors().forEach(e -> issues.add(new FieldIssue(field, e.getDefaultMessage())));
        });
        return problem(ErrorCode.VALIDATION_FAILED, "Request validation failed", issues, request);
    }

    /** Logs server-side failures raised by Spring itself (the 4xx ones are client mistakes, logged at DEBUG). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.is5xxServerError()) {
            log.error("Framework exception status={}", statusCode.value(), ex);
        } else {
            log.debug("Framework exception status={} type={}", statusCode.value(), ex.getClass().getSimpleName());
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    /** Adds code / traceId / timestamp to every problem body Spring builds for its own exceptions. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail pd
                && (pd.getProperties() == null || !pd.getProperties().containsKey("code"))) {
            enrich(pd, ErrorCode.fromStatus(statusCode), request);
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    // ------------------------------------------------------------------ helpers

    /** Builds a fully enriched problem+json response. */
    private ResponseEntity<Object> problem(
            ErrorCode code, String detail, List<FieldIssue> errors, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(code.getStatus(), detail);
        pd.setTitle(code.getTitle());
        if (errors != null && !errors.isEmpty()) {
            pd.setProperty("errors", errors);
        }
        enrich(pd, code, request);
        return ResponseEntity.status(code.getStatus()).body(pd);
    }

    /** Adds the common extension members and the request path as {@code instance}. */
    private void enrich(ProblemDetail pd, ErrorCode code, WebRequest request) {
        pd.setProperty("code", code.name());
        pd.setProperty("traceId", MDC.get(CorrelationIdFilter.MDC_KEY));
        pd.setProperty("timestamp", Instant.now().toString());
        if (pd.getInstance() == null && request instanceof ServletWebRequest servletRequest) {
            try {
                pd.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
            } catch (IllegalArgumentException ignored) {
                // Malformed path: omit "instance" rather than fail while reporting an error.
            }
        }
    }

    /** True if any exception in the cause chain is a connect/read timeout. */
    private static boolean isTimeout(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
