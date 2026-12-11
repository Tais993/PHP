package nl.tijsbeek.security;

import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

public final class JwtSigningKey {
    private JwtSigningKey() {}

    public static SecretKeySpec decode(String signingKey) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(signingKey.strip());
        } catch (IllegalArgumentException exception) {
            throw invalidSigningKey();
        }

        if (key.length < 32) {
            throw invalidSigningKey();
        }

        return new SecretKeySpec(key, "HmacSHA256");
    }

    private static IllegalArgumentException invalidSigningKey() {
        return new IllegalArgumentException("AUTH_SIGNING_KEY must be Base64 encoding of at least 32 bytes");
    }
}
