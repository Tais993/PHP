package nl.tijsbeek.exceptions;

public class DomainValidationException extends IllegalArgumentException {
    private final String field;

    public DomainValidationException(String field, String message) {
        this(field, message, null);
    }

    public DomainValidationException(String field, String message, Throwable cause) {
        super(message, cause);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
