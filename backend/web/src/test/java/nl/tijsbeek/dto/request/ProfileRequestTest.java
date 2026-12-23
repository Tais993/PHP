package nl.tijsbeek.dto.request;

import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProfileRequestTest {

    @Test
    void toStringOmitsSuppliedProfileFields() {
        ProfileRequest request = new ProfileRequest(JsonNullable.of("user@example.com"), JsonNullable.of("user"));

        assertEquals("ProfileRequest", request.toString());
    }
}
