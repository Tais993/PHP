package nl.tijsbeek.exceptions;

public class BoardMembershipConflictException extends RuntimeException {

    public BoardMembershipConflictException(String message) {
        super(message);
    }
}
