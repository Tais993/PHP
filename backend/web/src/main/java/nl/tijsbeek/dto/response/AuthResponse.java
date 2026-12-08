package nl.tijsbeek.dto.response;

import nl.tijsbeek.results.AuthenticationResult;
import org.jspecify.annotations.NonNull;

public record AuthResponse(
        AccountResponse account,
        String accessToken,
        String tokenType,
        int expiresInSeconds
) {
    public static @NonNull AuthResponse fromDomain(@NonNull AuthenticationResult result) {
        return new AuthResponse(
                new AccountResponse(result.account().getId(), result.account().getEmail()),
                result.accessToken().value(),
                "Bearer",
                result.accessToken().expiresInSeconds()
        );
    }

    public record AccountResponse(Long id, String email) {}
}
