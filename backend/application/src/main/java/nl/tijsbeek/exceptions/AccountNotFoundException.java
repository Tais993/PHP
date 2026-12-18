package nl.tijsbeek.exceptions;

public class AccountNotFoundException extends RuntimeException {
    public AccountNotFoundException() {
        super("Account was not found");
    }
}
