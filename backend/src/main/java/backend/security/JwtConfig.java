package backend.security;

import backend.config.AppProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Creates the JWT signer and verifier from {@code app.security.jwt.*}.
 *
 * <p>Algorithm: HS256 (shared secret). The decoder pins the algorithm, so tokens signed with
 * anything else (including "none") are rejected, and validates expiry, not-before, issuer and the user's token
 * version (see {@link TokenVersionValidator}).
 * To move to asymmetric signing (RS256) later, only this class and the secret property change.
 */
@Configuration
public class JwtConfig {

    private static SecretKey key(AppProperties props) {
        byte[] bytes = props.security().jwt().secret().getBytes(StandardCharsets.UTF_8);
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /** Signs access tokens. */
    @Bean
    public JwtEncoder jwtEncoder(AppProperties props) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key(props)));
    }

    /** Verifies the signature, expiry and issuer of every incoming bearer token. */
    @Bean
    public JwtDecoder jwtDecoder(AppProperties props, TokenVersionValidator tokenVersionValidator) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key(props))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> standard = JwtValidators.createDefaultWithIssuer(props.security().jwt().issuer());
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(standard, tokenVersionValidator));
        return decoder;
    }
}
