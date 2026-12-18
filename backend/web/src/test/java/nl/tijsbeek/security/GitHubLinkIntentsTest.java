package nl.tijsbeek.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GitHubLinkIntentsTest {

    @Test
    void consumesIntentOnlyOnceAndOnlyInTheStartingSession() {
        var intents = new GitHubLinkIntents();
        var request = new MockHttpServletRequest();
        String intent = intents.create(7L, request).orElseThrow();

        assertThat(intents.consume(intent, new MockHttpServletRequest())).isEmpty();
        assertThat(intents.consume(intent, request)).contains(7L);
        assertThat(intents.consume(intent, request)).isEmpty();
    }

    @Test
    void rejectsExpiredIntentInTheStartingSession() {
        Clock clock = mock(Clock.class);
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        when(clock.instant()).thenReturn(start);
        var intents = new GitHubLinkIntents(clock);
        var request = new MockHttpServletRequest();
        String intent = intents.create(7L, request).orElseThrow();

        when(clock.instant()).thenReturn(start.plusSeconds(600));

        assertThat(intents.consume(intent, request)).isEmpty();
    }
}
