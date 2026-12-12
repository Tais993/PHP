package nl.tijsbeek.exceptions;

public class AccountOwnsBoardsException extends RuntimeException {

    public AccountOwnsBoardsException(Throwable cause) {
        super("Transfer ownership of or delete your boards before deleting your account", cause);
    }
}
