package backend.exception;

/**
 * One validation problem in an error response's {@code errors} array.
 *
 * <p>Deliberately contains no "rejected value": echoing user input back can leak
 * sensitive data (passwords, card numbers) into responses and logs.
 *
 * @param field   name of the invalid field / parameter
 * @param message human-readable reason
 */
public record FieldIssue(String field, String message) {
}
