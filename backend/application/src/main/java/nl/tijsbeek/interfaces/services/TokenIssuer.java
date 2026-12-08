package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.results.AccessToken;

public interface TokenIssuer {

    void requireAvailable();

    AccessToken issue(long accountId);
}
