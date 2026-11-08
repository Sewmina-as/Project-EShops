package backend.exception;

/**
 * Base class for all business/domain exceptions that should become an HTTP error response.
 *
 * <p><b>Contract:</b> the message of an {@code ApiException} is returned to the client
 * verbatim, so it must never contain internals (SQL, hostnames, stack details). Put
 * sensitive context in the cause, which is only logged server-side.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public ApiException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ApiException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
