package nl.tijsbeek.dto.request;

import nl.tijsbeek.interfaces.services.FieldUpdate;
import org.openapitools.jackson.nullable.JsonNullable;

import static nl.tijsbeek.dto.FieldUpdateMapper.toFieldUpdate;

public record UpdateBoardRequest(
        JsonNullable<String> title,
        JsonNullable<String> description
) {
    public FieldUpdate<String> titleToFieldUpdate() {
        return toFieldUpdate(title);
    }

    public FieldUpdate<String> descriptionToFieldUpdate() {
        return toFieldUpdate(description);
    }
}
