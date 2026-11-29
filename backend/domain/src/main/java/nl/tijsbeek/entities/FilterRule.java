package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

public record FilterRule(
        FilterField field,
        FilterOperator operator,
        List<String> values
) {

    public FilterRule {
        if (field == null) {
            throw new DomainValidationException("field", "Filter field is required");
        }
        if (operator == null) {
            throw new DomainValidationException("operator", "Filter operator is required");
        }
        if (values != null && values.stream().anyMatch(Objects::isNull)) {
            throw new DomainValidationException("values", "Filter values cannot contain null");
        }
        values = values == null ? List.of() : List.copyOf(values);

        try {
            switch (field) {
                case STATUS -> validateStatusRule(operator, values);
                case TITLE -> validateTitleRule(operator, values);
                case DUE_DATE -> validateDueDateRule(operator, values);
            }
        } catch (NumberFormatException | DateTimeParseException exception) {
            throw new DomainValidationException("values", "Invalid filter value for " + field, exception);
        }
    }

    private static void validateStatusRule(FilterOperator operator, List<String> values) {
        if (operator != FilterOperator.IN && operator != FilterOperator.NOT_IN) {
            throw unsupportedOperator(FilterField.STATUS, operator);
        }
        if (values.isEmpty()) {
            throw new DomainValidationException("values", "Status filters require at least one value");
        }

        values.forEach(Long::parseLong);
    }

    private static void validateTitleRule(FilterOperator operator, List<String> values) {
        if (operator != FilterOperator.CONTAINS && operator != FilterOperator.EQUALS) {
            throw unsupportedOperator(FilterField.TITLE, operator);
        }
        if (values.size() != 1) {
            throw new DomainValidationException("values", "Title filters require exactly one value");
        }
    }

    private static void validateDueDateRule(FilterOperator operator, List<String> values) {
        int expectedValueCount = switch (operator) {
            case LESS_THAN_OR_EQUAL, GREATER_THAN_OR_EQUAL -> 1;
            case IS_NULL, IS_NOT_NULL -> 0;
            default -> throw unsupportedOperator(FilterField.DUE_DATE, operator);
        };

        if (values.size() != expectedValueCount) {
            String message = expectedValueCount == 0
                    ? "Due date null checks do not accept values"
                    : "Due date comparisons require exactly one value";
            throw new DomainValidationException("values", message);
        }

        if (!values.isEmpty()) {
            // Validates or it parses correctly, but doesn't need the value itself.
            LocalDateTime.parse(values.getFirst()); // NOSONAR
        }
    }

    private static DomainValidationException unsupportedOperator(FilterField field, FilterOperator operator) {
        return new DomainValidationException("operator", "Operator " + operator + " is not supported for " + field);
    }

    public enum FilterField {
        STATUS, TITLE, DUE_DATE
    }

    public enum FilterOperator {
        EQUALS, CONTAINS, IN, NOT_IN,
        LESS_THAN_OR_EQUAL, GREATER_THAN_OR_EQUAL, IS_NULL, IS_NOT_NULL
    }
}
