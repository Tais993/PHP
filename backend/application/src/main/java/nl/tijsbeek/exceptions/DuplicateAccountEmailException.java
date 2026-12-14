package nl.tijsbeek.exceptions;

public class DuplicateAccountEmailException extends RuntimeException {

    public DuplicateAccountEmailException() {
        this(null);
    }

    public DuplicateAccountEmailException(Throwable cause) {
        super("An account with this email already exists", cause);
    }
}
