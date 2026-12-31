package nl.tijsbeek.e2e;

import nl.tijsbeek.Main;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

import java.net.URI;

public class E2eApplication {
    public static void main(String[] args) {
        new SpringApplicationBuilder(Main.class, E2eApplication.class).run(args);
    }

    @Bean
    @Primary
    ClientRegistrationRepository e2eGitHubRegistrations(
            @Value("${e2e.github.provider-port:9001}") int providerPort,
            @Value("${app.auth.github.redirect-uri}") URI redirectUri) {
        String provider = "http://" + redirectUri.getHost() + ":" + providerPort;
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GITHUB.getBuilder("github")
                .clientId("e2e-client")
                .clientSecret("e2e-client-secret")
                .scope("user:email")
                .redirectUri(redirectUri.toString())
                .authorizationUri(provider + "/authorize")
                .tokenUri(provider + "/token")
                .userInfoUri(provider + "/user")
                .build());
    }
}
