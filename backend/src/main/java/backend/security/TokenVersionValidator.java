package backend.security;

import backend.model.User;
import backend.repository.UserRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Rejects access tokens that were revoked or whose user is gone or disabled.
 *
 * <p>Access tokens are stateless and normally valid until they expire. Each one carries the user's token
 * version ({@code tv} claim); bumping the version (password change, store suspension) therefore invalidates all
 * tokens issued before, instantly and exactly, with no clock-precision gaps. The price is one user lookup per
 * authenticated request: cheap in memory, and to be served from a small cache once the database is used.
 */
@Component
public class TokenVersionValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error REVOKED = new OAuth2Error("invalid_token", "The token is no longer valid.", null);

    private final UserRepository users;

    public TokenVersionValidator(UserRepository users) {
        this.users = users;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
        Object claim = jwt.getClaims().get("tv");
        int tokenVersion = claim instanceof Number n ? n.intValue() : -1;

        Optional<User> user = users.findById(userId);
        if (user.isEmpty() || !user.get().isEnabled() || user.get().getTokenVersion() != tokenVersion) {
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
