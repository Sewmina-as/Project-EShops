package backend.exception;

/**
 * Thrown when a call to an external system (payment gateway, ML service) fails.
 * Use {@link ErrorCode#UPSTREAM_TIMEOUT}, {@link ErrorCode#UPSTREAM_ERROR} or
 * {@link ErrorCode#SERVICE_UNAVAILABLE} depending on the failure. Keep the message
 * generic; attach the original exception as the cause for server-side logs.
 */
public class ExternalServiceException extends ApiException {

    public ExternalServiceException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
