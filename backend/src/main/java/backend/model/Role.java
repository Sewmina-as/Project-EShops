package backend.model;

/**
 * Authorization roles. Stored on the user and embedded in the access token's {@code roles}
 * claim; Spring Security maps each to the authority {@code ROLE_<name>}.
 *
 * <p>Clients can never choose their own role: public registration always creates CUSTOMER.
 */
public enum Role {
    CUSTOMER,
    VENDOR,
    ADMIN
}
