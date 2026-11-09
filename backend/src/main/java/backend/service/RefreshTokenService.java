package backend.service;

import backend.config.AppProperties;
import backend.exception.ApiException;
import backend.exception.ErrorCode;
import backend.model.RefreshToken;
import backend.repository.RefreshTokenRepository;
import backend.security.SecurityAuditLogger;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Creates, rotates and revokes refresh tokens.
 *
 * <ul>
 *   <li>Tokens are 256 random bits; only their SHA-256 hash is stored.</li>
 *   <li><b>Rotation</b>: every refresh consumes the presented token and issues a new one in the same family.</li>
 *   <li><b>Reuse detection</b>: presenting a token that was already used (or losing a concurrent race)
 *       revokes the whole family, forcing the legitimate user and any thief to sign in again.</li>
 * </ul>
 * All failures return the same generic error so clients cannot tell why a token was refused.
 */
@Service
public class RefreshTokenService {

    /** Outcome of a successful rotation. */
    public record Rotation(UUID userId, String newRawToken) {
    }

    private final SecureRandom random = new SecureRandom();
    private final RefreshTokenRepository repository;
    private final AppProperties.Jwt settings;
    private final Clock clock;
    private final SecurityAuditLogger audit;

    public RefreshTokenService(RefreshTokenRepository repository, AppProperties props, Clock clock,
                               SecurityAuditLogger audit) {
        this.repository = repository;
        this.settings = props.security().jwt();
        this.clock = clock;
        this.audit = audit;
    }

    /** Starts a new token family (used at login). @return the raw token to give to the client */
    public String issueNewFamily(UUID userId) {
        return issue(userId, UUID.randomUUID());
    }

    /**
     * Consumes {@code rawToken} and issues its successor.
     *
     * @throws ApiException INVALID_REFRESH_TOKEN if the token is unknown, expired, revoked or reused
     */
    public Rotation rotate(String rawToken, String ip) {
        RefreshToken token = repository.findByHash(hash(rawToken))
                .orElseThrow(() -> rejected(ip, "unknown_token"));

        if (token.revoked()) {
            repository.revokeFamily(token.familyId());
            audit.refreshReuseDetected(token.userId(), ip);
            throw invalid();
        }
        if (token.expiresAt().isBefore(clock.instant())) {
            repository.revokeFamily(token.familyId());
            throw rejected(ip, "expired");
        }
        // Atomic: only one concurrent caller can win. A loser means the token was used twice.
        if (!repository.revokeIfActive(token.tokenHash())) {
            repository.revokeFamily(token.familyId());
            audit.refreshReuseDetected(token.userId(), ip);
            throw invalid();
        }
        return new Rotation(token.userId(), issue(token.userId(), token.familyId()));
    }

    /** Revokes the whole family of the given token (logout). Silent if the token is unknown. */
    public void revokeFamilyOf(String rawToken) {
        repository.findByHash(hash(rawToken)).ifPresent(t -> repository.revokeFamily(t.familyId()));
    }

    /** Revokes every refresh token of the user, ending all of their sessions. */
    public void revokeAllForUser(UUID userId) {
        repository.revokeAllForUser(userId);
    }

    /** Revokes a family directly (e.g. when the owning user is no longer allowed to sign in). */
    public void revokeFamily(UUID familyId) {
        repository.revokeFamily(familyId);
    }

    private String issue(UUID userId, UUID familyId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = clock.instant().plus(settings.refreshTokenTtl());
        repository.save(new RefreshToken(hash(raw), userId, familyId, expires, false));
        return raw;
    }

    private ApiException rejected(String ip, String reason) {
        audit.refreshRejected(ip, reason);
        return invalid();
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.INVALID_REFRESH_TOKEN, "The refresh token is invalid or has expired.");
    }

    private static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
