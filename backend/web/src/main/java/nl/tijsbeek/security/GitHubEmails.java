package nl.tijsbeek.security;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

@Component
class GitHubEmails {

    private static final int PAGE_SIZE = 100;
    private final RestClient restClient;

    GitHubEmails(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(5000);
        this.restClient = builder.requestFactory(requestFactory).build();
    }

    Optional<String> findVerifiedPrimary(OAuth2AuthorizedClient client) {
        String profileUri = client.getClientRegistration().getProviderDetails().getUserInfoEndpoint().getUri();
        Objects.requireNonNull(profileUri);

        for (int page = 1; ; page++) {
            URI uri = UriComponentsBuilder.fromUriString(profileUri).pathSegment("emails")
                    .queryParam("per_page", PAGE_SIZE).queryParam("page", page).build().toUri();

            GitHubEmailResponse[] emails = restClient.get().uri(uri)
                    .headers(headers -> headers.setBearerAuth(client.getAccessToken().getTokenValue()))
                    .header(HttpHeaders.USER_AGENT, "Personal-Home-Page")
                    .accept(MediaType.valueOf("application/vnd.github+json"))
                    .retrieve().body(GitHubEmailResponse[].class);

            if (emails == null) {
                return Optional.empty();
            }

            Optional<String> primary = Arrays.stream(emails)
                    .filter(GitHubEmails::isVerifiedPrimaryMail)
                    .map(GitHubEmailResponse::email)
                    .filter(GitHubEmails::isValidMail)
                    .findFirst();

            if (primary.isPresent() || emails.length < PAGE_SIZE) {
                return primary;
            }
        }
    }

    private static boolean isVerifiedPrimaryMail(GitHubEmailResponse email) {
        return email.primary() && email.verified();
    }

    private static boolean isValidMail(String email) {
        return email != null && !email.isBlank();
    }

    private record GitHubEmailResponse(String email, boolean primary, boolean verified) {}
}
