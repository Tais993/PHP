package nl.tijsbeek.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import nl.tijsbeek.entities.ExternalIdentityProvider;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.ExternalIdentityConflictException;
import nl.tijsbeek.exceptions.TokenIssuanceUnavailableException;
import nl.tijsbeek.exceptions.VerifiedEmailRequiredException;
import nl.tijsbeek.interfaces.services.ExternalAuthenticationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.util.Set;

@Component
public class GitHubOAuthHandler {

    public static final String ERROR_GITHUB_FAILED = "error=github_failed";
    private final ExternalAuthenticationService authentication;
    private final GitHubEmails emails;
    private final GitHubHandoffTickets tickets;
    private final URI frontendCallback;

    GitHubOAuthHandler(ExternalAuthenticationService authentication, GitHubEmails emails, GitHubHandoffTickets tickets,
                       @Value("${app.auth.github.frontend-callback-uri}") URI frontendCallback) {
        if (!frontendCallback.isAbsolute() || frontendCallback.getHost() == null
                || !Set.of("http", "https").contains(frontendCallback.getScheme())
                || frontendCallback.getUserInfo() != null || frontendCallback.getQuery() != null
                || frontendCallback.getFragment() != null) {
            throw new IllegalArgumentException("GITHUB_OAUTH_FRONTEND_CALLBACK_URI must be an HTTP(S) URL without a query or fragment");
        }
        this.authentication = authentication;
        this.emails = emails;
        this.tickets = tickets;
        this.frontendCallback = frontendCallback;
    }

    public void success(HttpServletRequest request, HttpServletResponse response, OAuth2AuthorizedClient client) {
        clearSession(request);
        if (client == null) {
            redirect(response, ERROR_GITHUB_FAILED);
            return;
        }

        try {
            long accountId = authentication.resolve(ExternalIdentityProvider.GITHUB, client.getPrincipalName(),
                    () -> emails.findVerifiedPrimary(client));
            redirect(response, tickets.create(accountId).map(ticket -> "ticket=" + ticket)
                    .orElse("error=github_unavailable"));
        } catch (VerifiedEmailRequiredException | DomainValidationException _) {
            redirect(response, "error=github_email_required");
        } catch (DuplicateAccountEmailException _) {
            redirect(response, "error=github_email_conflict");
        } catch (TokenIssuanceUnavailableException _) {
            unavailable(response);
        } catch (RestClientException | ExternalIdentityConflictException _) {
            redirect(response, ERROR_GITHUB_FAILED);
        }
    }

    public void failure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) {
        clearSession(request);
        boolean cancelled = exception instanceof OAuth2AuthenticationException oauth
                && OAuth2ErrorCodes.ACCESS_DENIED.equals(oauth.getError().getErrorCode());
        redirect(response, cancelled ? "error=github_cancelled" : ERROR_GITHUB_FAILED);
    }

    public void unavailable(HttpServletResponse response) {
        redirect(response, "error=github_unavailable");
    }

    private static void clearSession(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private void redirect(HttpServletResponse response, String fragment) {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader(HttpHeaders.LOCATION, frontendCallback.toASCIIString() + "#" + fragment);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
    }
}
