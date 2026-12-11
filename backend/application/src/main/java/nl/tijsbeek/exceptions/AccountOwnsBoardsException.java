package nl.tijsbeek.exceptions;

public class AccountOwnsBoardsException extends RuntimeException {

    public AccountOwnsBoardsException(Throwable cause) {
        super("Delete your boards before deleting your account", cause);
    }
}
