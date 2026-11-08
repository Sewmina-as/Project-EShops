package backend.exception;

/**
 * Thrown when a requested entity does not exist. Maps to HTTP 404 / {@code RESOURCE_NOT_FOUND}.
 *
 * <p>Replaces the earlier version that extended {@code ErrorResponseException}; it now
 * participates in the common {@link ApiException} hierarchy.
 */
public class ResourceNotFoundException extends ApiException {

    /** Free-form message. */
    public ResourceNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }

    /** Convenience: "Product not found with id 42". */
    public ResourceNotFoundException(String resource, Object id) {
        this(resource + " not found with id " + id);
    }
}
