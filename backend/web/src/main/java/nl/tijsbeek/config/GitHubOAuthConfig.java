package nl.tijsbeek.config;

import nl.tijsbeek.security.GitHubOAuthHandler;
import nl.tijsbeek.security.GitHubLinkIntents;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.user.OAuth2User;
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
                                            GitHubOAuthHandler handler, GitHubLinkIntents linkIntents,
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
                        .authorizationEndpoint(endpoint -> endpoint
                                .authorizationRequestResolver(linkResolver(registrations, authorizationBasePath))
                                .authorizationRequestRepository(linkIntents))
                        .clientRegistrationRepository(registrations)
                        .authorizedClientRepository(authorizedClients)
                        .redirectionEndpoint(endpoint -> endpoint.baseUri(callbackPath))
                        .successHandler((request, response, authentication) -> handler.success(request, response,
                                authorizedClients.loadAuthorizedClient(GITHUB, authentication, request),
                                ((OAuth2User) authentication.getPrincipal()).getAttribute("login")))
                        .failureHandler(handler::failure))
                .build();
    }

    private OAuth2AuthorizationRequestResolver linkResolver(ClientRegistrationRepository registrations, String basePath) {
        var delegate = new DefaultOAuth2AuthorizationRequestResolver(registrations, basePath);
        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return bindIntent(request, delegate.resolve(request));
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
                return bindIntent(request, delegate.resolve(request, registrationId));
            }

            private OAuth2AuthorizationRequest bindIntent(HttpServletRequest request, OAuth2AuthorizationRequest authorization) {
                String intent = request.getParameter(GitHubLinkIntents.PARAMETER);
                if (authorization == null || intent == null) {
                    return authorization;
                }
                return OAuth2AuthorizationRequest.from(authorization)
                        .attributes(attributes -> attributes.put(GitHubLinkIntents.PARAMETER, intent))
                        .build();
            }
        };
    }
}
