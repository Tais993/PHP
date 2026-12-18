package nl.tijsbeek.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import nl.tijsbeek.dto.request.ExchangeRequest;
import nl.tijsbeek.dto.response.AuthResponse;
import nl.tijsbeek.dto.response.LinkResponse;
import nl.tijsbeek.interfaces.services.ExternalAuthenticationService;
import nl.tijsbeek.results.AuthenticationResult;
import nl.tijsbeek.security.GitHubHandoffTickets;
import nl.tijsbeek.security.GitHubLinkIntents;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
public class GitHubAuthController {

    private final GitHubHandoffTickets tickets;
    private final ExternalAuthenticationService authentication;

    private final GitHubLinkIntents linkIntents;
    private final ClientRegistrationRepository registrations;
    private final String authorizationBasePath;

    public GitHubAuthController(GitHubHandoffTickets tickets, ExternalAuthenticationService authentication,
                                GitHubLinkIntents linkIntents, ClientRegistrationRepository registrations,
                                @Value("${app.auth.github.authorization-base-path}") String authorizationBasePath) {
        this.linkIntents = linkIntents;
        this.registrations = registrations;
        this.authorizationBasePath = authorizationBasePath;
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

    @PostMapping("/account/github/link")
    public ResponseEntity<LinkResponse> link(@AuthenticationPrincipal Long accountId, HttpServletRequest request) {
        if (registrations.findByRegistrationId("github") == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "GitHub linking is unavailable");
        }
        String intent = linkIntents.create(accountId, request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "GitHub linking is temporarily unavailable"));
        String authorizationUrl = UriComponentsBuilder.fromPath(request.getContextPath())
                .path(authorizationBasePath).pathSegment("github")
                .queryParam(GitHubLinkIntents.PARAMETER, intent).build().toUriString();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new LinkResponse(authorizationUrl));
    }
}
