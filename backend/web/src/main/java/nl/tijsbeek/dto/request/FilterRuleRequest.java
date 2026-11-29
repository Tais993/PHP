package nl.tijsbeek.dto.request;

import nl.tijsbeek.entities.FilterRule;
import nl.tijsbeek.entities.FilterRule.FilterField;
import nl.tijsbeek.entities.FilterRule.FilterOperator;

import java.util.List;

public record FilterRuleRequest(
        FilterField field,
        FilterOperator operator,
        List<String> values
) {
    public FilterRule toDomain() {
        return new FilterRule(field, operator, values);
    }
}
