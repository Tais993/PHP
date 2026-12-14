package nl.tijsbeek.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ExchangeRequest(@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{43}") String ticket) {
    @Override
    public String toString() {
        return "ExchangeRequest";
    }
}
