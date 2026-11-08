package backend.service;

import backend.config.AppProperties;
import backend.dto.LoginRequest;
import backend.dto.RegisterRequest;
import backend.dto.TokenResponse;
import backend.dto.UserResponse;
import backend.exception.ApiException;
import backend.exception.ErrorCode;
import backend.model.Role;
import backend.model.User;
import backend.security.SecurityAuditLogger;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/**
 * Registration, login, token refresh and logout.
 *
 * <p>Security rules implemented here:
 * <ul>
 *   <li>Wrong password, unknown email, disabled account and locked account all produce the
 *       <b>same</b> generic 401, so attackers cannot discover which emails exist.</li>
 *   <li>For unknown emails a dummy password hash is still verified so response time does not reveal them.</li>
 *   <li>After {@code app.security.max-failed-attempts} consecutive failures the account is locked
 *       for {@code app.security.lock-duration}.</li>
 *   <li>Every outcome is written to the audit log.</li>
 * </ul>
 */
@Service
public class AuthService {

    private static final String GENERIC_LOGIN_ERROR = "Invalid email or password, or the account is temporarily locked.";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final SecurityAuditLogger audit;
    private final AppProperties.Security settings;
    private final Clock clock;
    private final String dummyHash;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, JwtService jwtService,
                       RefreshTokenService refreshTokens, SecurityAuditLogger audit, AppProperties props, Clock clock) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
        this.settings = props.security();
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password");
    }

    /** Public sign-up: always creates a CUSTOMER. */
    public UserResponse register(RegisterRequest request, String ip) {
        User user = userService.createUser(request.email(), request.password(), request.fullName(),
                Set.of(Role.CUSTOMER));
        audit.registered(user.getId(), ip);
        return UserResponse.from(user);
    }

    /** Verifies credentials and issues an access + refresh token pair. */
    public TokenResponse login(LoginRequest request, String ip) {
        Instant now = clock.instant();
        Optional<User> found = userService.findByEmail(request.email());

        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyHash); // equalise timing
            audit.loginFailure(request.email(), ip, "unknown_user");
            throw invalidCredentials();
        }
        User user = found.get();

        if (!user.isEnabled()) {
            audit.loginFailure(request.email(), ip, "disabled");
            throw invalidCredentials();
        }
        if (user.isLocked(now)) {
            audit.loginFailure(request.email(), ip, "locked");
            throw invalidCredentials();
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            boolean nowLocked = user.registerFailedLogin(now, settings.maxFailedAttempts(), settings.lockDuration());
            userService.save(user);
            audit.loginFailure(request.email(), ip, "bad_password");
            if (nowLocked) {
                audit.accountLocked(user.getId(), ip);
            }
            throw invalidCredentials();
        }

        user.resetFailedLogins();
        userService.save(user);
        audit.loginSuccess(user.getId(), ip);
        return tokensFor(user, refreshTokens.issueNewFamily(user.getId()));
    }

    /** Exchanges a valid refresh token for a new pair (the old refresh token stops working). */
    public TokenResponse refresh(String rawRefreshToken, String ip) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(rawRefreshToken, ip);
        User user = userService.findById(rotation.userId())
                .filter(User::isEnabled)
                .orElseThrow(() -> {
                    refreshTokens.revokeFamilyOf(rotation.newRawToken());
                    return new ApiException(ErrorCode.INVALID_REFRESH_TOKEN,
                            "The refresh token is invalid or has expired.");
                });
        audit.tokenRefreshed(user.getId(), ip);
        return tokensFor(user, rotation.newRawToken());
    }

    /** Ends the session by revoking the token's whole family. Idempotent; never reveals whether the token existed. */
    public void logout(String rawRefreshToken, String ip) {
        refreshTokens.revokeFamilyOf(rawRefreshToken);
        audit.logout(ip);
    }

    private TokenResponse tokensFor(User user, String rawRefreshToken) {
        return new TokenResponse(jwtService.issueAccessToken(user), "Bearer",
                jwtService.accessTokenTtl().toSeconds(), rawRefreshToken);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, GENERIC_LOGIN_ERROR);
    }
}
