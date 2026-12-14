package nl.tijsbeek.dto.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExchangeRequestTest {

    @Test
    void toStringOmitsTicket() {
        ExchangeRequest request = new ExchangeRequest("t".repeat(43));

        assertEquals("ExchangeRequest", request.toString());
    }
}
