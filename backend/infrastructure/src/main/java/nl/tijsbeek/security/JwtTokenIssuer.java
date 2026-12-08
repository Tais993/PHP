package nl.tijsbeek.security;

import nl.tijsbeek.exceptions.TokenIssuanceUnavailableException;
import nl.tijsbeek.interfaces.services.TokenIssuer;
import nl.tijsbeek.results.AccessToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

@Component
public class JwtTokenIssuer implements TokenIssuer {
    private static final MacAlgorithm SIGNING_ALGORITHM = MacAlgorithm.HS256;
    private static final int MIN_KEY_BYTES = 32;

    private final JwtEncoder encoder;
    private final int expiresInSeconds;

    public JwtTokenIssuer(@Value("${app.auth.signing-key}") String signingKey,
                          @Value("${app.auth.token-expiry-seconds}") int expiresInSeconds) {
        if (expiresInSeconds <= 0) {
            throw new IllegalArgumentException("AUTH_TOKEN_EXPIRY_SECONDS must be positive");
        }
        this.expiresInSeconds = expiresInSeconds;
        this.encoder = signingKey.isBlank() ? null : createEncoder(signingKey.strip());
    }

    @Override
    public void requireAvailable() {
        if (encoder == null) {
            throw new TokenIssuanceUnavailableException();
        }
    }

    @Override
    public AccessToken issue(long accountId) {
        requireAvailable();
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(Long.toString(accountId))
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(expiresInSeconds))
                .build();
        JwsHeader header = JwsHeader.with(SIGNING_ALGORITHM).type("JWT").build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresInSeconds);
    }

    private static JwtEncoder createEncoder(String signingKey) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(signingKey);
        } catch (IllegalArgumentException exception) {
            throw invalidSigningKey();
        }
        if (key.length < MIN_KEY_BYTES) {
            throw invalidSigningKey();
        }
        return NimbusJwtEncoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .algorithm(SIGNING_ALGORITHM)
                .build();
    }

    private static IllegalArgumentException invalidSigningKey() {
        return new IllegalArgumentException("AUTH_SIGNING_KEY must be Base64 encoding of at least 32 bytes");
    }
}
