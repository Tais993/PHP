package nl.tijsbeek.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GitHubHandoffTicketsTest {

    @Test
    void consumesTicketOnlyOnce() {
        var tickets = new GitHubHandoffTickets();
        String ticket = tickets.create(7L).orElseThrow();

        assertThat(tickets.consume(ticket)).contains(7L);
        assertThat(tickets.consume(ticket)).isEmpty();
    }

    @Test
    void rejectsTicketAtExpiration() {
        Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(issuedAt);
        var tickets = new GitHubHandoffTickets(clock);
        String ticket = tickets.create(7L).orElseThrow();

        when(clock.instant()).thenReturn(issuedAt.plusSeconds(60));

        assertThat(tickets.consume(ticket)).isEmpty();
    }
}
