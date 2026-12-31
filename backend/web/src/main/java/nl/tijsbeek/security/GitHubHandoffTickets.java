package nl.tijsbeek.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class GitHubHandoffTickets {

    private static final Duration DEFAULT_LIFETIME = Duration.ofSeconds(60);
    private static final int CAPACITY = 4096;

    private final Map<String, Ticket> tickets = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final Duration lifetime;

    @Autowired
    public GitHubHandoffTickets() {
        this(Clock.systemUTC());
    }

    GitHubHandoffTickets(Clock clock) {
        this(clock, DEFAULT_LIFETIME);
    }

    GitHubHandoffTickets(Clock clock, Duration lifetime) {
        this.clock = clock;
        this.lifetime = lifetime;
    }

    synchronized Optional<String> create(long accountId) {
        Instant now = clock.instant();

        tickets.values().removeIf(this::isExpiredTicket);

        if (tickets.size() >= CAPACITY) {
            return Optional.empty();
        }

        byte[] secret = new byte[32];
        String value;
        do {
            random.nextBytes(secret);
            value = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);

        } while (tickets.containsKey(value));

        tickets.put(value, new Ticket(accountId, now.plus(lifetime)));
        return Optional.of(value);
    }

    public synchronized Optional<Long> consume(String value) {
        Ticket ticket = tickets.remove(value);

        return Optional.ofNullable(ticket)
                .filter(this::isUnexpiredTicket)
                .map(Ticket::accountId);
    }


    private boolean isExpiredTicket(Ticket candidate) {
        return !isUnexpiredTicket(candidate);
    }

    private boolean isUnexpiredTicket(Ticket candidate) {
        return candidate.expiresAt().isAfter(clock.instant());
    }

    private record Ticket(long accountId, Instant expiresAt) {}
}
