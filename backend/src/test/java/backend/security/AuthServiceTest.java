package backend.security;

import backend.dto.LoginRequest;
import backend.dto.RegisterRequest;
import backend.dto.TokenResponse;
import backend.exception.ApiException;
import backend.exception.ConflictException;
import backend.exception.ErrorCode;
import backend.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Service-level tests for registration, login, lockout and refresh-token rotation, using the
 * real in-memory repositories and the real password encoder / JWT signer.
 */
@SpringBootTest
class AuthServiceTest {

    private static final String PASSWORD = "Str0ngPassw0rd!";
    private static final String IP = "127.0.0.1";

    @Autowired
    private AuthService authService;

    private String newUser() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        authService.register(new RegisterRequest(email, PASSWORD, "Test User"), IP);
        return email;
    }

    @Test
    void registerNormalisesEmailAndRejectsDuplicates() {
        String email = newUser();
        assertThatThrownBy(() ->
                authService.register(new RegisterRequest(email.toUpperCase(), PASSWORD, "Dup"), IP))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginSucceedsWithCorrectPassword() {
        String email = newUser();
        TokenResponse tokens = authService.login(new LoginRequest(email, PASSWORD), IP);

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
        assertThat(tokens.tokenType()).isEqualTo("Bearer");
    }

    @Test
    void unknownEmailAndWrongPasswordGiveTheSameError() {
        String email = newUser();

        ApiException wrongPassword = catchApi(() -> authService.login(new LoginRequest(email, "Wrong-pass-123"), IP));
        ApiException unknownUser = catchApi(() ->
                authService.login(new LoginRequest("nobody-" + UUID.randomUUID() + "@example.com", PASSWORD), IP));

        assertThat(wrongPassword.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
        assertThat(unknownUser.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
        assertThat(wrongPassword.getMessage()).isEqualTo(unknownUser.getMessage());
    }

    @Test
    void accountLocksAfterTooManyFailuresEvenWithCorrectPassword() {
        String email = newUser();
        for (int i = 0; i < 5; i++) {
            catchApi(() -> authService.login(new LoginRequest(email, "Wrong-pass-123"), IP));
        }

        ApiException locked = catchApi(() -> authService.login(new LoginRequest(email, PASSWORD), IP));
        assertThat(locked.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void refreshRotatesTokenAndOldOneStopsWorking() {
        String email = newUser();
        TokenResponse first = authService.login(new LoginRequest(email, PASSWORD), IP);

        TokenResponse second = authService.refresh(first.refreshToken(), IP);
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());

        // Re-using the first token is treated as theft ...
        ApiException reuse = catchApi(() -> authService.refresh(first.refreshToken(), IP));
        assertThat(reuse.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);

        // ... and revokes the whole family, including the newest token.
        ApiException family = catchApi(() -> authService.refresh(second.refreshToken(), IP));
        assertThat(family.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
    }

    @Test
    void logoutRevokesTheSession() {
        String email = newUser();
        TokenResponse tokens = authService.login(new LoginRequest(email, PASSWORD), IP);

        authService.logout(tokens.refreshToken(), IP);

        ApiException after = catchApi(() -> authService.refresh(tokens.refreshToken(), IP));
        assertThat(after.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
    }

    @Test
    void garbageRefreshTokenIsRejected() {
        ApiException ex = catchApi(() -> authService.refresh("not-a-real-token", IP));
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
    }

    private static ApiException catchApi(Runnable action) {
        try {
            action.run();
        } catch (ApiException e) {
            return e;
        }
        throw new AssertionError("Expected an ApiException");
    }
}
