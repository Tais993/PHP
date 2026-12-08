package nl.tijsbeek.results;

import nl.tijsbeek.entities.Account;

public record AuthenticationResult(Account account, AccessToken accessToken) {
}
