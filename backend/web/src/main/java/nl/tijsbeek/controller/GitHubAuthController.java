package nl.tijsbeek.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import nl.tijsbeek.dto.response.AuthResponse;
import nl.tijsbeek.results.AuthenticationResult;
import nl.tijsbeek.security.GitHubHandoffTickets;
import nl.tijsbeek.services.ExternalAuthenticationService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class GitHubAuthController {

    private final GitHubHandoffTickets tickets;
    private final ExternalAuthenticationService authentication;

    public GitHubAuthController(GitHubHandoffTickets tickets, ExternalAuthenticationService authentication) {
        this.tickets = tickets;
        this.authentication = authentication;
    }

    @PostMapping(path = "/auth/github/exchange", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuthResponse> exchange(@Valid @RequestBody ExchangeRequest request) {

        AuthenticationResult result = tickets.consume(request.ticket()).flatMap(authentication::issueSession)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "This GitHub sign-in has expired or was already used. Start GitHub sign-in again."));

        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AuthResponse.fromDomain(result));
    }

    public record ExchangeRequest(@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{43}") String ticket) {}
}
