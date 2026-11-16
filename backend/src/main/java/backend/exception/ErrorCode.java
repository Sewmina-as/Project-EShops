package backend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Stable, machine-readable error codes returned in the {@code code} field of every
 * error response. The frontend should branch on these, never on message text.
 *
 * <p>Each code maps to exactly one HTTP status. Order matters for
 * {@link #fromStatus(HttpStatusCode)}: the first code declared for a status is the default.
 */
public enum ErrorCode {

    BAD_REQUEST(HttpStatus.BAD_REQUEST, "Bad request"),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication required"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Access denied"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
    CONFLICT(HttpStatus.CONFLICT, "Conflict"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Too many requests"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error"),
    UPSTREAM_ERROR(HttpStatus.BAD_GATEWAY, "Upstream service error"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable"),
    UPSTREAM_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "Upstream service timed out"),
    // Specific 401 codes are declared last so fromStatus(401) still resolves to UNAUTHORIZED.
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid credentials"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Invalid refresh token"),
    PAYLOAD_TOO_LARGE(HttpStatus.valueOf(413), "Payload too large");

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    /**
     * Resolves the default code for a raw HTTP status (used for errors raised by
     * Spring itself, e.g. 405 or 415). Unknown 4xx fall back to BAD_REQUEST, 5xx to INTERNAL_ERROR.
     */
    public static ErrorCode fromStatus(HttpStatusCode statusCode) {
        for (ErrorCode code : values()) {
            if (code.status.value() == statusCode.value()) {
                return code;
            }
        }
        return statusCode.is4xxClientError() ? BAD_REQUEST : INTERNAL_ERROR;
    }
}
