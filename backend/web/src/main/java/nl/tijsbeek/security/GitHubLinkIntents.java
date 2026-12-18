package nl.tijsbeek.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

@Component
public class GitHubLinkIntents implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    public static final String PARAMETER = "link_intent";
    private final GitHubHandoffTickets intents;

    private final HttpSessionOAuth2AuthorizationRequestRepository requests =
            new HttpSessionOAuth2AuthorizationRequestRepository();

    @Autowired
    public GitHubLinkIntents() {
        this(Clock.systemUTC());
    }

    GitHubLinkIntents(Clock clock) {
        this.intents = new GitHubHandoffTickets(clock, Duration.ofMinutes(10));
    }

    public Optional<String> create(long accountId, HttpServletRequest request) {
        return intents.create(accountId).map(intent -> {
            request.getSession().setAttribute(PARAMETER, intent);
            return intent;
        });
    }

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        return requests.loadAuthorizationRequest(request);
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorization, HttpServletRequest request,
                                         HttpServletResponse response) {
        requests.saveAuthorizationRequest(authorization, request, response);
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request, HttpServletResponse response) {
        OAuth2AuthorizationRequest authorization = requests.removeAuthorizationRequest(request, response);
        if (authorization != null) {
            request.setAttribute(PARAMETER, authorization.getAttribute(PARAMETER));
        }
        return authorization;
    }

    Optional<Long> consume(String intent, HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null || !intent.equals(session.getAttribute(PARAMETER))) {
            return Optional.empty();
        }
        return intents.consume(intent);
    }
}
