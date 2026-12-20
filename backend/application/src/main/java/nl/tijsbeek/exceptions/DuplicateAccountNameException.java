package nl.tijsbeek.exceptions;

public class DuplicateAccountNameException extends RuntimeException {
    public DuplicateAccountNameException(Throwable cause) {
        super("An account with this handle already exists", cause);
    }
}
