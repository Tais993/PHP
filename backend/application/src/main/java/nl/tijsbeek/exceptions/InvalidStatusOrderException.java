package nl.tijsbeek.exceptions;

public class InvalidStatusOrderException extends RuntimeException {
    public InvalidStatusOrderException(String message) {
        super(message);
    }
}
