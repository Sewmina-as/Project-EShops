package backend.service;

import backend.exception.ApiException;
import backend.exception.BadRequestException;
import backend.exception.ErrorCode;
import backend.model.User;
import backend.security.SecurityAuditLogger;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Self-service account security. Changing the password requires the current one, must differ from it,
 * and signs the user out of every session: all refresh tokens are revoked and all access tokens are invalidated
 * immediately (token version), so no old token keeps working.
 */
@Service
public class AccountService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;
    private final SecurityAuditLogger audit;

    public AccountService(UserService userService, PasswordEncoder passwordEncoder, RefreshTokenService refreshTokens,
                          SecurityAuditLogger audit) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
    }

    /**
     * @throws ApiException        (BAD_REQUEST) if the current password is wrong
     * @throws BadRequestException if the new password equals the current one
     */
    public void changePassword(UUID userId, String currentPassword, String newPassword, String ip) {
        User user = userService.getById(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            audit.passwordChangeRejected(userId, ip);
            throw new ApiException(ErrorCode.BAD_REQUEST, "The current password is incorrect.");
        }
        if (currentPassword.equals(newPassword)) {
            throw new BadRequestException("The new password must be different from the current one.");
        }
        userService.setPassword(user, newPassword);
        userService.revokeAccessTokens(user);   // existing access tokens stop working at once
        refreshTokens.revokeAllForUser(userId);
        audit.passwordChanged(userId, ip);
    }
}
