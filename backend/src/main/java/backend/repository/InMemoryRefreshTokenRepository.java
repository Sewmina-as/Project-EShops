package backend.repository;

import backend.model.RefreshToken;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary in-memory refresh-token store (cleared on restart, so everyone must log in again
 * after a restart). Replace with a database table plus a scheduled purge of expired rows.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryRefreshTokenRepository implements RefreshTokenRepository {

    private final Map<String, RefreshToken> byHash = new ConcurrentHashMap<>();

    @Override
    public void save(RefreshToken token) {
        byHash.put(token.tokenHash(), token);
    }

    @Override
    public Optional<RefreshToken> findByHash(String tokenHash) {
        return Optional.ofNullable(byHash.get(tokenHash));
    }

    @Override
    public boolean revokeIfActive(String tokenHash) {
        boolean[] changed = {false};
        byHash.computeIfPresent(tokenHash, (hash, token) -> {
            if (token.revoked()) {
                return token;
            }
            changed[0] = true;
            return token.asRevoked();
        });
        return changed[0];
    }

    @Override
    public void revokeFamily(UUID familyId) {
        byHash.replaceAll((hash, token) -> token.familyId().equals(familyId) ? token.asRevoked() : token);
    }

    @Override
    public void revokeAllForUser(UUID userId) {
        byHash.replaceAll((hash, token) -> token.userId().equals(userId) ? token.asRevoked() : token);
    }
}
