package nl.tijsbeek.exceptions;

public class VerifiedEmailRequiredException extends RuntimeException {

    public VerifiedEmailRequiredException() {
        super("Verify a primary email address with your sign-in provider, then try again");
    }
}
