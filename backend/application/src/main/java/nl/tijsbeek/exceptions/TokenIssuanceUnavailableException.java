package nl.tijsbeek.exceptions;

public class TokenIssuanceUnavailableException extends RuntimeException {

    public TokenIssuanceUnavailableException() {
        super("Authentication is temporarily unavailable");
    }
}
