package nl.tijsbeek.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import nl.tijsbeek.entities.Account;
import tools.jackson.databind.annotation.JsonDeserialize;

public record RegistrationRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = Account.MAX_EMAIL_LENGTH, message = "Email cannot exceed " + Account.MAX_EMAIL_LENGTH + " characters")
        @JsonDeserialize(using = AuthRequest.StringDeserializer.class) String email,
        @JsonDeserialize(using = AuthRequest.StringDeserializer.class) String password,
        @JsonDeserialize(using = AuthRequest.StringDeserializer.class) String name
) {
    public RegistrationRequest {
        if (email != null) {
            email = email.strip();
        }
    }

    @Override
    public String toString() {
        return "RegistrationRequest";
    }
}
