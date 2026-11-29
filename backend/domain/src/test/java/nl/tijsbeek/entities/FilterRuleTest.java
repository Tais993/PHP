package nl.tijsbeek.entities;

import nl.tijsbeek.entities.FilterRule.FilterField;
import nl.tijsbeek.entities.FilterRule.FilterOperator;
import nl.tijsbeek.exceptions.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FilterRuleTest {

    @ParameterizedTest
    @MethodSource("invalidOperatorsAndValueCounts")
    void constructor_InvalidOperatorOrValueCount_IdentifiesInvalidField(
            FilterField field,
            FilterOperator operator,
            List<String> values,
            String invalidField
    ) {
        // Act & Assert
        DomainValidationException exception = assertThrows(DomainValidationException.class,
                () -> new FilterRule(field, operator, values));
        assertEquals(invalidField, exception.getField());
    }

    @ParameterizedTest
    @MethodSource("invalidValueFormats")
    void constructor_InvalidValueFormat_PreservesParseFailure(
            FilterField field,
            FilterOperator operator,
            String value,
            Class<? extends RuntimeException> expectedCause
    ) {
        List<String> values = List.of(value);

        // Act & Assert
        DomainValidationException exception = assertThrows(DomainValidationException.class,
                () -> new FilterRule(field, operator, values));
        assertEquals("values", exception.getField());
        assertEquals("Invalid filter value for " + field, exception.getMessage());
        assertInstanceOf(expectedCause, exception.getCause());
    }

    @Test
    void constructor_MissingFieldOperatorOrValue_IdentifiesInvalidField() {
        assertEquals("field", assertThrows(DomainValidationException.class,
                () -> new FilterRule(null, FilterOperator.CONTAINS, List.of("a"))).getField());
        assertEquals("operator", assertThrows(DomainValidationException.class,
                () -> new FilterRule(FilterField.TITLE, null, List.of("a"))).getField());
        assertEquals("values", assertThrows(DomainValidationException.class,
                () -> new FilterRule(FilterField.TITLE, FilterOperator.CONTAINS,
                        Collections.singletonList(null))).getField());
    }

    @Test
    void constructor_DueDateNullCheckWithNullValues_DefaultsToEmptyList() {
        // Act
        FilterRule rule = new FilterRule(FilterField.DUE_DATE, FilterOperator.IS_NULL, null);

        // Assert
        assertEquals(List.of(), rule.values());
    }

    private static Stream<Arguments> invalidOperatorsAndValueCounts() {
        return Stream.of(
                Arguments.of(FilterField.STATUS, FilterOperator.EQUALS, List.of("1"), "operator"),
                Arguments.of(FilterField.STATUS, FilterOperator.IN, List.of(), "values"),
                Arguments.of(FilterField.TITLE, FilterOperator.CONTAINS, List.of("first", "second"), "values"),
                Arguments.of(FilterField.DUE_DATE, FilterOperator.EQUALS, List.of("2026-11-19T12:00"), "operator"),
                Arguments.of(FilterField.DUE_DATE, FilterOperator.LESS_THAN_OR_EQUAL, List.of(), "values"),
                Arguments.of(FilterField.DUE_DATE, FilterOperator.IS_NULL, List.of("2026-11-19T12:00"), "values")
        );
    }

    private static Stream<Arguments> invalidValueFormats() {
        return Stream.of(
                Arguments.of(FilterField.STATUS, FilterOperator.IN, "not-a-number", NumberFormatException.class),
                Arguments.of(FilterField.DUE_DATE, FilterOperator.GREATER_THAN_OR_EQUAL, "not-a-date",
                        DateTimeParseException.class)
        );
    }
}
