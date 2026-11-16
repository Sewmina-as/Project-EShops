package backend.exception;

/** Thrown when a request body exceeds {@code app.limits.max-request-bytes}. HTTP 413. */
public class PayloadTooLargeException extends ApiException {

    public PayloadTooLargeException() {
        super(ErrorCode.PAYLOAD_TOO_LARGE, "The request is too large.");
    }
}
