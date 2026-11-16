package backend.service;

import backend.config.AppProperties;
import backend.model.Role;
import backend.model.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Issues signed, short-lived access tokens.
 *
 * <p>Claims: {@code iss}, {@code sub} (user id), {@code iat}, {@code exp}, {@code jti} (unique id)
 * and {@code roles}. No personal data beyond the id is placed in the token, because JWTs are
 * only signed, not encrypted.
 */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final AppProperties.Jwt settings;
    private final Clock clock;

    public JwtService(JwtEncoder encoder, AppProperties props, Clock clock) {
        this.encoder = encoder;
        this.settings = props.security().jwt();
        this.clock = clock;
    }

    /** @return a signed JWT for the user */
    public String issueAccessToken(User user) {
        Instant now = clock.instant();
        List<String> roles = user.getRoles().stream().map(Role::name).sorted().toList();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(settings.issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(settings.accessTokenTtl()))
                .id(UUID.randomUUID().toString())
                .claim("roles", roles)
                .claim("tv", user.getTokenVersion())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** @return access-token lifetime, reported to clients as {@code expiresIn} */
    public Duration accessTokenTtl() {
        return settings.accessTokenTtl();
    }
}
