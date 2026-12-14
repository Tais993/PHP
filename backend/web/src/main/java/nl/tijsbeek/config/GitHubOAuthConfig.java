package nl.tijsbeek.config;

import nl.tijsbeek.security.GitHubOAuthHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.util.UriComponentsBuilder;

import static java.util.Objects.requireNonNull;

@Configuration
class GitHubOAuthConfig {

    public static final String GITHUB = "github";

    @Bean
    ClientRegistrationRepository gitHubClientRegistrations(
            @Value("${app.auth.github.client-id}") String clientId,
            @Value("${app.auth.github.client-secret}") String clientSecret,
            @Value("${app.auth.github.redirect-uri}") String redirectUri) {

        if (clientId.isBlank() || clientSecret.isBlank()) {
            return _ -> null;
        }

        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GITHUB.getBuilder(GITHUB)
                .clientId(clientId)
                .clientSecret(clientSecret)
                .redirectUri(redirectUri)
                .scope("user:email")
                .build());
    }

    @Bean
    @Order(1)
    SecurityFilterChain gitHubOAuthSecurity(HttpSecurity http, ClientRegistrationRepository registrations,
                                            GitHubOAuthHandler handler,
                                            @Value("${app.auth.github.authorization-base-path}") String authorizationBasePath,
                                            @Value("${app.auth.github.callback-path}") String callbackPath) {

        String authorizationPath = requireNonNull(
                UriComponentsBuilder.fromPath(authorizationBasePath).pathSegment(GITHUB).build().getPath(),
                "GitHub OAuth authorization path is required");
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        http.securityMatcher(new OrRequestMatcher(
                        paths.matcher(HttpMethod.GET, authorizationPath),
                        paths.matcher(HttpMethod.GET, callbackPath)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);

        if (registrations.findByRegistrationId(GITHUB) == null) {
            return http.authorizeHttpRequests(requests -> requests.anyRequest().denyAll())
                    .exceptionHandling(errors -> errors.authenticationEntryPoint(
                            (request, response, exception) -> handler.unavailable(response)))
                    .build();
        }

        HttpSessionOAuth2AuthorizedClientRepository authorizedClients = new HttpSessionOAuth2AuthorizedClientRepository();

        return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .oauth2Login(oauth -> oauth
                        .loginPage(authorizationPath)
                        .authorizationEndpoint(endpoint -> endpoint.baseUri(authorizationBasePath))
                        .clientRegistrationRepository(registrations)
                        .authorizedClientRepository(authorizedClients)
                        .redirectionEndpoint(endpoint -> endpoint.baseUri(callbackPath))
                        .successHandler((request, response, authentication) -> handler.success(request, response,
                                authorizedClients.loadAuthorizedClient(GITHUB, authentication, request)))
                        .failureHandler(handler::failure))
                .build();
    }
}
