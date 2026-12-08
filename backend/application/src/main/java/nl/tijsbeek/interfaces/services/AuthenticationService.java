package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.results.AuthenticationResult;

public interface AuthenticationService {

    AuthenticationResult register(String email, String password);

    AuthenticationResult login(String email, String password);
}
