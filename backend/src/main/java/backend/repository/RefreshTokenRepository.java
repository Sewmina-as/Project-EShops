package backend.repository;

import backend.model.RefreshToken;

import java.util.Optional;
import java.util.UUID;

/**
 * Storage abstraction for refresh-token records. The atomic {@link #revokeIfActive(String)}
 * maps to {@code UPDATE ... SET revoked = true WHERE hash = ? AND revoked = false}, which is
 * what makes concurrent reuse of one token detectable.
 */
public interface RefreshTokenRepository {

    void save(RefreshToken token);

    Optional<RefreshToken> findByHash(String tokenHash);

    /** @return true only for the single caller that flipped the token from active to revoked */
    boolean revokeIfActive(String tokenHash);

    /** Revokes every token in the rotation chain. */
    void revokeFamily(UUID familyId);

    /** Revokes every token of the user (password change: signs the user out everywhere). */
    void revokeAllForUser(UUID userId);
}
