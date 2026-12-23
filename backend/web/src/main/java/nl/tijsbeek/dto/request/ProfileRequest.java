package nl.tijsbeek.dto.request;

import jakarta.validation.constraints.Email;
import nl.tijsbeek.inputs.FieldUpdate;
import org.openapitools.jackson.nullable.JsonNullable;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.Locale;

import static nl.tijsbeek.dto.FieldUpdateMapper.toFieldUpdate;

public record ProfileRequest(
        @JsonDeserialize(contentUsing = AuthRequest.StringDeserializer.class)
        JsonNullable<@Email(message = "Email must be a valid email address") String> email,
        @JsonDeserialize(contentUsing = AuthRequest.StringDeserializer.class)
        JsonNullable<String> name
) {
    public ProfileRequest {
        String value = email.orElse(null);
        if (value != null) {
            email = JsonNullable.of(value.strip().toLowerCase(Locale.ROOT));
        }
    }

    public FieldUpdate<String> emailToFieldUpdate() {
        return toFieldUpdate(email);
    }

    public FieldUpdate<String> nameToFieldUpdate() {
        return toFieldUpdate(name);
    }

    @Override
    public String toString() {
        return "ProfileRequest";
    }
}
