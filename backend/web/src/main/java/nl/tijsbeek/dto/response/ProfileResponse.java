package nl.tijsbeek.dto.response;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.entities.ExternalIdentity;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record ProfileResponse(String email, String name, boolean githubConnected, @Nullable String githubLogin) {

    /**
     * Maps an account and its optional GitHub identity to a profile.
     * A linked identity can have no stored login.
     */
    public static ProfileResponse fromDomain(Account account, Optional<ExternalIdentity> github) {
        return new ProfileResponse(account.getEmail(), account.getName(), github.isPresent(),
                github.map(ExternalIdentity::login).orElse(null));
    }
}
