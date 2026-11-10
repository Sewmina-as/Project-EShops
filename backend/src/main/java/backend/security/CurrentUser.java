package backend.security;

import backend.exception.ApiException;
import backend.exception.ErrorCode;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;

/** Reads the signed-in user's id from a verified access token. */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** @return the user id stored in the token's {@code sub} claim */
    public static UUID id(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Authentication is required to access this resource.");
        }
    }

    /** @return true if the token carries the ADMIN role */
    public static boolean isAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("ADMIN");
    }
}
