package backend.exception;

/**
 * Thrown when the request conflicts with current state: duplicate email, insufficient
 * stock, stale version (optimistic locking), reused idempotency key. HTTP 409.
 */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
