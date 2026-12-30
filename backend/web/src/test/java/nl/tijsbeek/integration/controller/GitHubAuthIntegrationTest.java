package nl.tijsbeek.integration.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.auth.signing-key=" + IntegrationTestBase.SIGNING_KEY,
        "app.auth.github.authorization-base-path=" + GitHubAuthIntegrationTest.AUTHORIZATION_BASE_PATH,
        "app.auth.github.callback-path=" + GitHubAuthIntegrationTest.CALLBACK_PATH,
        "app.auth.github.frontend-callback-uri=" + GitHubAuthIntegrationTest.FRONTEND_CALLBACK
})
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class GitHubAuthIntegrationTest extends IntegrationTestBase {

    static final String FRONTEND_CALLBACK = "https://frontend.example/auth/github/callback";
    static final String AUTHORIZATION_BASE_PATH = "/oauth/start";
    static final String CALLBACK_PATH = "/oauth/github/callback";
    private static final String BACKEND_CALLBACK = "http://localhost/api" + CALLBACK_PATH;
    private static final String SUBJECT = "1234567890";
    private static final String VERIFIED_EMAIL = """
            [{"email":" Ada@Example.COM ","primary":true,"verified":true}]
            """;

    private static final AtomicReference<String> LOGIN = new AtomicReference<>();
    private static final AtomicReference<String> EMAILS = new AtomicReference<>();
    private static final AtomicReference<String> SECOND_EMAIL_PAGE = new AtomicReference<>();
    private static final AtomicReference<String> TOKEN_REQUEST = new AtomicReference<>();
    private static final AtomicInteger EMAIL_REQUESTS = new AtomicInteger();
    private static HttpServer provider;

    @TestBean(methodName = "mockRegistrations")
    private ClientRegistrationRepository gitHubClientRegistrations;

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    GitHubAuthIntegrationTest(JdbcTemplate jdbc, MockMvc mockMvc, ObjectMapper objectMapper) {
        super(jdbc);
        this.jdbc = jdbc;
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    static ClientRegistrationRepository mockRegistrations() throws IOException {
        provider = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        provider.createContext("/token", exchange -> {
            TOKEN_REQUEST.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            json(exchange, 200, """
                    {"access_token":"github-access-token","scope":"user:email","token_type":"bearer"}
                    """);
        });
        provider.createContext("/user", exchange -> providerResource(exchange, """
                {"id":1234567890,"login":"%s","email":null}
                """.formatted(LOGIN.get())));
        provider.createContext("/user/emails", exchange -> {
            EMAIL_REQUESTS.incrementAndGet();
            String page = UriComponentsBuilder.fromUri(exchange.getRequestURI()).build().getQueryParams()
                    .getFirst("page");
            if ("1".equals(page)) {
                providerResource(exchange, EMAILS.get());
            } else if ("2".equals(page)) {
                providerResource(exchange, SECOND_EMAIL_PAGE.get());
            } else {
                json(exchange, 400, "{}");
            }
        });
        provider.start();
        String base = "http://127.0.0.1:" + provider.getAddress().getPort();
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GITHUB.getBuilder("github")
                .clientId("client-id").clientSecret("client-secret").scope("user:email")
                .redirectUri(BACKEND_CALLBACK).authorizationUri(base + "/authorize")
                .tokenUri(base + "/token").userInfoUri(base + "/user").build());
    }

    @AfterAll
    static void stopProvider() {
        if (provider != null) {
            provider.stop(0);
        }
    }

    @BeforeEach
    void resetProvider() {
        LOGIN.set("octocat");
        EMAILS.set(VERIFIED_EMAIL);
        SECOND_EMAIL_PAGE.set("[]");
        EMAIL_REQUESTS.set(0);
        TOKEN_REQUEST.set(null);
    }

    @Test
    void exchangesOneTimeTicketForBearerSessionAndSignsInAgainBySubject() throws Exception {
        LOGIN.set("OctoCat");
        String ticket = ticketFrom(complete(start()));
        assertThat(TOKEN_REQUEST.get()).contains("code=test-code", "code_verifier=");
        JsonNode session = exchangeSession(ticket);
        long accountId = session.path("account").path("id").asLong();
        assertThat(session.path("account").path("email").asString()).isEqualTo("ada@example.com");
        assertThat(jdbc.queryForMap("SELECT provider, subject, account_id FROM account_identity"))
                .containsEntry("provider", "GITHUB").containsEntry("subject", SUBJECT).containsEntry("account_id", accountId);
        assertThat(jdbc.queryForObject("SELECT name FROM account WHERE id = ?", String.class, accountId))
                .isEqualTo("OctoCat");
        assertThat(jdbc.queryForObject("SELECT password_hash FROM account WHERE id = ?", String.class, accountId)).isNull();
        mockMvc.perform(get("/api/boards").contextPath("/api")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.path("accessToken").asString()))
                .andExpect(status().isOk());
        exchange(ticket).andExpect(status().isUnauthorized());

        EMAILS.set("[]");
        JsonNode returning = exchangeSession(ticketFrom(complete(start())));
        assertThat(returning.path("account")).isEqualTo(session.path("account"));
        assertThat(EMAIL_REQUESTS).hasValue(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM account_identity", Long.class)).isEqualTo(1L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"octocat", "OctoCat", "xy"})
    void generatesAnIdBasedHandleWhenGitHubLoginIsTakenOrInvalid(String login) throws Exception {
        LOGIN.set(login);
        jdbc.update("UPDATE account SET name = 'octocat' WHERE id = ?", ownerAccountId());
        long blocker = createAccount("blocker@example.com");
        jdbc.update("UPDATE account SET name = ? WHERE id = ?", "user-" + (blocker + 1), blocker);

        JsonNode session = exchangeSession(ticketFrom(complete(start())));
        long accountId = session.path("account").path("id").asLong();
        assertThat(accountId).isGreaterThan(blocker + 1);
        assertThat(jdbc.queryForObject("SELECT name FROM account WHERE id = ?", String.class, accountId))
                .isEqualTo("user-" + accountId);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[]",
            """
                    [{"email":"ada@example.com","primary":true,"verified":false},
                     {"email":"other@example.com","primary":false,"verified":true}]
                    """,
            """
                    [{"email":null,"primary":true,"verified":true},
                     {"email":" ","primary":true,"verified":true}]
                    """
    })
    void requiresVerifiedPrimaryEmailForNewIdentity(String emails) throws Exception {
        EMAILS.set(emails);

        complete(start()).andExpect(redirectedUrl(FRONTEND_CALLBACK + "#error=github_email_required"));

        assertThat(EMAIL_REQUESTS).hasValue(1);
        assertNoGitHubAccount();
    }

    @Test
    void findsVerifiedPrimaryEmailOnSecondPage() throws Exception {
        EMAILS.set(IntStream.range(0, 100)
                .mapToObj(index -> """
                        {"email":"other%d@example.com","primary":false,"verified":true}
                        """.formatted(index))
                .collect(Collectors.joining(",", "[", "]")));
        SECOND_EMAIL_PAGE.set(VERIFIED_EMAIL);

        JsonNode session = exchangeSession(ticketFrom(complete(start())));

        assertThat(session.path("account").path("email").asString()).isEqualTo("ada@example.com");
        assertThat(EMAIL_REQUESTS).hasValue(2);
    }

    @Test
    void rejectsMalformedAndUnknownHandoffTickets() throws Exception {
        exchange("invalid").andExpect(status().isBadRequest());
        exchange("a".repeat(43)).andExpect(status().isUnauthorized());
        assertNoGitHubAccount();
    }

    @Test
    void rejectsNormalizedEmailCollisionWithoutLinking() throws Exception {
        EMAILS.set("""
                [{"email":" BOARD-OWNER@Example.COM ","primary":true,"verified":true}]
                """);

        complete(start()).andExpect(redirectedUrl(FRONTEND_CALLBACK + "#error=github_email_conflict"));

        assertNoGitHubAccount();
    }

    @Test
    void redirectsCancellationWithoutCallingGitHub() throws Exception {
        Authorization authorization = start();
        mockMvc.perform(get("/api" + CALLBACK_PATH).contextPath("/api").session(authorization.session())
                        .param("state", authorization.state()).param("error", "access_denied"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(FRONTEND_CALLBACK + "#error=github_cancelled"));
        assertThat(authorization.session().isInvalid()).isTrue();
        assertThat(TOKEN_REQUEST.get()).isNull();
        assertNoGitHubAccount();
    }

    @Test
    void rejectsInvalidOAuthStateWithoutCallingGitHub() throws Exception {
        Authorization authorization = start();
        mockMvc.perform(get("/api" + CALLBACK_PATH).contextPath("/api").session(authorization.session())
                        .param("state", "wrong-state").param("code", "test-code"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(FRONTEND_CALLBACK + "#error=github_failed"));
        assertThat(TOKEN_REQUEST.get()).isNull();
        assertNoGitHubAccount();
    }

    @Test
    void protectedApiRejectsOAuthSessionAndGitHubAccessToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        var authorities = AuthorityUtils.createAuthorityList("OAUTH2_USER");
        var user = new DefaultOAuth2User(authorities, Map.of("id", SUBJECT), "id");
        var context = new SecurityContextImpl(new OAuth2AuthenticationToken(user, authorities, "github"));
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

        mockMvc.perform(get("/api/boards").contextPath("/api").session(session))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/boards").contextPath("/api").session(session)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer github-access-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/account").contextPath("/api").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":null}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updatesOnlyTheAuthenticatedAccountAndValidatesEmail() throws Exception {
        JsonNode session = exchangeSession(ticketFrom(complete(start())));
        String bearer = "Bearer " + session.path("accessToken").asString();
        mockMvc.perform(get("/api/account").contextPath("/api")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/account/github/link").contextPath("/api")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/account/github").contextPath("/api")).andExpect(status().isUnauthorized());

        updateEmail(bearer, "invalid").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("email"));
        updateEmail(bearer, " BOARD-OWNER@Example.COM ").andExpect(status().isConflict())
                .andExpect(jsonPath("$.field").value("email"));
        updateEmail(bearer, " NEW@Example.COM ").andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("new@example.com"));
        mockMvc.perform(get("/api/account").contextPath("/api").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("new@example.com"))
                .andExpect(jsonPath("$.githubConnected").value(true)).andExpect(jsonPath("$.githubLogin").value("octocat"));
        assertThat(jdbc.queryForObject("SELECT email FROM account WHERE id = ?", String.class, ownerAccountId()))
                .isEqualTo("board-owner@example.com");
    }

    @Test
    void linksOnlyTheAccountThatStartedOAuthAndUnlinksOnlyTheCaller() throws Exception {
        long other = createAccount("other@example.com");
        String settings = "https://frontend.example/account/settings#";

        complete(startLink(ownerAccountId())).andExpect(redirectedUrl(settings + "github=linked"));
        assertThat(EMAIL_REQUESTS).hasValue(0);
        complete(startLink(other)).andExpect(redirectedUrl(settings + "error=github_identity_conflict"));
        mockMvc.perform(asAccount(delete("/api/account/github").contextPath("/api"), other))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT account_id FROM account_identity", Long.class)).isEqualTo(ownerAccountId());
        performAsOwner(mockMvc, delete("/api/account/github").contextPath("/api"))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM account_identity", Long.class)).isZero();
    }

    @Test
    void displaysLegacyConnectionAndCapturesLoginOnTheNextSignIn() throws Exception {
        jdbc.update("INSERT INTO account_identity (provider, subject, account_id) VALUES ('GITHUB', ?, ?)",
                SUBJECT, ownerAccountId());

        performAsOwner(mockMvc, get("/api/account").contextPath("/api"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.githubConnected").value(true))
                .andExpect(jsonPath("$.githubLogin").doesNotExist());
        exchangeSession(ticketFrom(complete(start())));
        performAsOwner(mockMvc, get("/api/account").contextPath("/api"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.githubLogin").value("octocat"));
        assertThat(EMAIL_REQUESTS).hasValue(0);
    }

    @Test
    void updateProfile_EmptyPatch_ReturnsCurrentProfile() throws Exception {
        JsonNode session = exchangeSession(ticketFrom(complete(start())));
        String bearer = "Bearer " + session.path("accessToken").asString();

        patchProfile(bearer, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.name").value("octocat"))
                .andExpect(jsonPath("$.githubConnected").value(true))
                .andExpect(jsonPath("$.githubLogin").value("octocat"));

        mockMvc.perform(get("/api/account").contextPath("/api").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.name").value("octocat"));
    }

    @Test
    void updatesOnlyTheCallersHandleAndKeepsGitHubConnected() throws Exception {
        JsonNode session = exchangeSession(ticketFrom(complete(start())));
        String bearer = "Bearer " + session.path("accessToken").asString();
        jdbc.update("UPDATE account SET name = 'taken' WHERE id = ?", ownerAccountId());

        mockMvc.perform(get("/api/account").contextPath("/api").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("octocat"));

        for (String invalid : new String[]{" ab ", "", "ab", "a".repeat(33)}) {
            patchProfile(bearer, objectMapper.createObjectNode().put("name", invalid).toString())
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        }
        patchProfile(bearer, "{\"email\":null,\"name\":\"new-handle\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("email"));
        patchProfile(bearer, "{\"email\":true}")
                .andExpect(status().isBadRequest());
        patchProfile(bearer, "{\"name\":null}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        patchProfile(bearer, "{\"name\":123}")
                .andExpect(status().isBadRequest());
        patchProfile(bearer, "{\"email\":\"new@example.com\",\"name\":\"Taken\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.field").value("name"));
        mockMvc.perform(get("/api/account").contextPath("/api").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.name").value("octocat"));

        patchProfile(bearer, objectMapper.createObjectNode().put("name", "OctoCat")
                .put("accountId", ownerAccountId()).toString())
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("OctoCat"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.githubLogin").value("octocat"));
        performAsOwner(mockMvc, get("/api/account").contextPath("/api"))
                .andExpect(jsonPath("$.name").value("taken"));
        patchProfile(bearer, "{\"email\":\"new@example.com\",\"name\":\"second-handle\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("second-handle"))
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }

    private ResultActions patchProfile(String bearer, String body) throws Exception {
        return mockMvc.perform(patch("/api/account").contextPath("/api")
                .header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions updateEmail(String bearer, String email) throws Exception {
        return patchProfile(bearer,
                objectMapper.createObjectNode().put("email", email).put("accountId", ownerAccountId()).toString());
    }

    private Authorization startLink(long accountId) throws Exception {
        var result = mockMvc.perform(asAccount(post("/api/account/github/link").contextPath("/api"), accountId))
                .andExpect(status().isOk()).andReturn();
        String url = objectMapper.readTree(result.getResponse().getContentAsString()).path("authorizationUrl").asString();
        return start(get(URI.create(url)).contextPath("/api").session((MockHttpSession) result.getRequest().getSession(false)));
    }

    private Authorization start() throws Exception {
        return start(get("/api" + AUTHORIZATION_BASE_PATH + "/github").contextPath("/api"));
    }

    private Authorization start(MockHttpServletRequestBuilder request) throws Exception {
        var result = mockMvc.perform(request).andExpect(status().isFound()).andReturn();
        var params = UriComponentsBuilder.fromUri(URI.create(result.getResponse().getRedirectedUrl()))
                .build().getQueryParams();
        assertThat(params.getFirst("scope")).isEqualTo("user:email");
        assertThat(params.getFirst("code_challenge_method")).isEqualTo("S256");
        return new Authorization((MockHttpSession) result.getRequest().getSession(false),
                URLDecoder.decode(params.getFirst("state"), StandardCharsets.UTF_8));
    }

    private ResultActions complete(Authorization authorization) throws Exception {
        ResultActions result = mockMvc.perform(get("/api" + CALLBACK_PATH).contextPath("/api")
                        .session(authorization.session()).param("code", "test-code").param("state", authorization.state()))
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
        assertThat(authorization.session().isInvalid()).isTrue();
        return result;
    }

    private String ticketFrom(ResultActions response) {
        String location = response.andReturn().getResponse().getRedirectedUrl();
        assertThat(location).matches(FRONTEND_CALLBACK + "#ticket=[A-Za-z0-9_-]{43}");
        return URI.create(location).getFragment().substring("ticket=".length());
    }

    private JsonNode exchangeSession(String ticket) throws Exception {
        var response = exchange(ticket).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse();
        return objectMapper.readTree(response.getContentAsString());
    }

    private ResultActions exchange(String ticket) throws Exception {
        return mockMvc.perform(post("/api/auth/github/exchange").contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON).content("{\"ticket\":\"" + ticket + "\"}"));
    }

    private void assertNoGitHubAccount() {
        assertThat(jdbc.queryForList("SELECT id FROM account", Long.class)).containsExactly(ownerAccountId());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM account_identity", Long.class)).isZero();
    }

    private static void providerResource(HttpExchange exchange, String body) throws IOException {
        if ("Bearer github-access-token".equals(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION))) {
            json(exchange, 200, body);
        } else {
            json(exchange, 401, "{}");
        }
    }

    private static void json(HttpExchange exchange, int status, String body) throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private record Authorization(MockHttpSession session, String state) {}
}
