package nl.tijsbeek.exceptions;

public class BoardMembershipNotFoundException extends RuntimeException {

    public BoardMembershipNotFoundException(String message) {
        super(message);
    }
}
