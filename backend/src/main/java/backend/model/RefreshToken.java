package backend.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Server-side record of an issued refresh token.
 *
 * <p>Only the SHA-256 <em>hash</em> of the token is stored, so a leaked data store cannot be
 * used to impersonate users. Tokens form a "family": each refresh revokes the used token and
 * issues a new one in the same family. Presenting an already-revoked token signals theft and
 * revokes the whole family.
 *
 * @param tokenHash hex SHA-256 of the raw token (lookup key)
 * @param userId    owner
 * @param familyId  rotation chain identifier
 * @param expiresAt hard expiry
 * @param revoked   true once used, logged out, or invalidated
 */
public record RefreshToken(String tokenHash, UUID userId, UUID familyId, Instant expiresAt, boolean revoked) {

    /** @return a copy of this token marked as revoked */
    public RefreshToken asRevoked() {
        return new RefreshToken(tokenHash, userId, familyId, expiresAt, true);
    }
}
