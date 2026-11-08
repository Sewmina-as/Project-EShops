package backend.exception;

/** Thrown for a semantically invalid request (not a field-level validation error). HTTP 400. */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(ErrorCode.BAD_REQUEST, message);
    }
}
