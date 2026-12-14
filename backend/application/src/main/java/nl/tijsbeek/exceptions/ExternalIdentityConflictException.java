package nl.tijsbeek.exceptions;

public class ExternalIdentityConflictException extends RuntimeException {

    public ExternalIdentityConflictException(Throwable cause) {
        super("This external identity already belongs to an account", cause);
    }
}
