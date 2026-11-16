package backend.hardening;

import backend.model.Role;
import backend.model.User;
import backend.repository.UserRepository;
import backend.security.TokenVersionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Unit tests of access-token revocation by token version. */
class TokenVersionValidatorTest {

    private final UserRepository users = mock(UserRepository.class);
    private final TokenVersionValidator validator = new TokenVersionValidator(users);
    private final User user = new User(UUID.randomUUID(), "a@example.com", "A", "{hash}", Set.of(Role.CUSTOMER),
            Instant.now());

    private Jwt token(String subject, Object version) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "HS256").subject(subject)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        if (version != null) {
            builder.claim("tv", version);
        }
        return builder.build();
    }

    private boolean accepts(Jwt jwt) {
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        return !result.hasErrors();
    }

    @Test
    void acceptsATokenWithTheCurrentVersion() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThat(accepts(token(user.getId().toString(), 0))).isTrue();
        assertThat(accepts(token(user.getId().toString(), 0L))).isTrue();
    }

    @Test
    void rejectsTokensIssuedBeforeTheVersionWasBumped() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        Jwt old = token(user.getId().toString(), user.getTokenVersion());

        user.bumpTokenVersion();

        assertThat(accepts(old)).isFalse();
        assertThat(accepts(token(user.getId().toString(), user.getTokenVersion()))).isTrue();
    }

    @Test
    void rejectsUnknownDisabledAndMalformedTokens() {
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThat(accepts(token(UUID.randomUUID().toString(), 0))).isFalse();   // unknown user
        assertThat(accepts(token("not-a-uuid", 0))).isFalse();                    // bad subject
        assertThat(accepts(token(user.getId().toString(), null))).isFalse();      // no version claim

        user.setEnabled(false);
        assertThat(accepts(token(user.getId().toString(), 0))).isFalse();         // disabled account
    }
}
