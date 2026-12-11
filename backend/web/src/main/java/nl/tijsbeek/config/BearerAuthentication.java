package nl.tijsbeek.config;

import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.security.JwtSigningKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Component
public class BearerAuthentication {
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtDecoder decoder;
    private final AccountRepository accountRepository;

    public BearerAuthentication(@Value("${app.auth.signing-key}") String signingKey, AccountRepository accountRepository) {
        this.decoder = signingKey.isBlank() ? null : NimbusJwtDecoder.withSecretKey(JwtSigningKey.decode(signingKey))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        this.accountRepository = accountRepository;
    }

    public long requireAccountId(String authorization) {
        if (decoder == null || authorization == null
                || !authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            throw unauthorized();
        }

        try {
            Jwt token = decoder.decode(authorization.substring(BEARER_PREFIX.length()).strip());
            long accountId = Long.parseLong(token.getSubject());

            if (accountId <= 0 || token.getExpiresAt() == null || !Instant.now().isBefore(token.getExpiresAt())
                    || !accountRepository.existsById(accountId)) {
                throw unauthorized();
            }

            return accountId;
        } catch (JwtException | NumberFormatException exception) {
            throw unauthorized();
        }
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A valid bearer access token is required");
    }
}
