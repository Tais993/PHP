package nl.tijsbeek.dto.request;

import nl.tijsbeek.entities.FilterRule;
import nl.tijsbeek.exceptions.DomainValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record ReplaceFilterRulesRequest(List<FilterRuleRequest> filterRules) {
    public ReplaceFilterRulesRequest {
        if (filterRules == null || filterRules.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("filterRules must be an array of filter rules");
        }
    }

    public List<FilterRule> toDomain() {
        List<FilterRule> rules = new ArrayList<>(filterRules.size());

        // This is used to clarify which filter does not meet validation
        for (int i = 0; i < filterRules.size(); i++) {
            try {
                rules.add(filterRules.get(i).toDomain());
            } catch (DomainValidationException exception) {
                throw new DomainValidationException(
                        "filterRules[" + i + "]." + exception.getField(), exception.getMessage(), exception);
            }
        }

        return List.copyOf(rules);
    }
}
