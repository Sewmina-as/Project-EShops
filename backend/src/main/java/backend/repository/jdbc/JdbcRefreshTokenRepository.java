package backend.repository.jdbc;

import backend.model.RefreshToken;
import backend.repository.RefreshTokenRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link RefreshTokenRepository}. {@link #revokeIfActive} is a single conditional
 * UPDATE, so of several simultaneous uses of one token exactly one wins (that is what makes token reuse detectable).
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcRefreshTokenRepository implements RefreshTokenRepository {

    private final JdbcClient jdbc;

    public JdbcRefreshTokenRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(RefreshToken token) {
        jdbc.sql("INSERT INTO refresh_tokens (token_hash, user_id, family_id, expires_at, revoked) "
                        + "VALUES (:hash, :user, :family, :expires, :revoked)")
                .param("hash", token.tokenHash()).param("user", token.userId()).param("family", token.familyId())
                .param("expires", Sql.ts(token.expiresAt())).param("revoked", token.revoked()).update();
    }

    @Override
    public Optional<RefreshToken> findByHash(String tokenHash) {
        return jdbc.sql("SELECT token_hash, user_id, family_id, expires_at, revoked FROM refresh_tokens "
                        + "WHERE token_hash = :hash").param("hash", tokenHash)
                .query((rs, i) -> new RefreshToken(rs.getString("token_hash"), Sql.uuid(rs, "user_id"),
                        Sql.uuid(rs, "family_id"), Sql.instant(rs, "expires_at"), rs.getBoolean("revoked")))
                .optional();
    }

    @Override
    public boolean revokeIfActive(String tokenHash) {
        return jdbc.sql("UPDATE refresh_tokens SET revoked = true WHERE token_hash = :hash AND revoked = false")
                .param("hash", tokenHash).update() == 1;
    }

    @Override
    public void revokeFamily(UUID familyId) {
        jdbc.sql("UPDATE refresh_tokens SET revoked = true WHERE family_id = :family AND revoked = false")
                .param("family", familyId).update();
    }

    @Override
    public void revokeAllForUser(UUID userId) {
        jdbc.sql("UPDATE refresh_tokens SET revoked = true WHERE user_id = :user AND revoked = false")
                .param("user", userId).update();
    }
}
