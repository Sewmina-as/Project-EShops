package backend.exception;

/** Thrown by the rate-limit filter when a client exceeds its quota. HTTP 429. */
public class TooManyRequestsException extends ApiException {

    public TooManyRequestsException() {
        super(ErrorCode.TOO_MANY_REQUESTS, "Too many requests. Please wait a moment and try again.");
    }
}
