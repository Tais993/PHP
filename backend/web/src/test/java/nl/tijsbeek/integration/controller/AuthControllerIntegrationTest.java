package nl.tijsbeek.integration.controller;

import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.auth.signing-key=" + IntegrationTestBase.SIGNING_KEY,
        "app.auth.token-expiry-seconds=" + AuthControllerIntegrationTest.EXPIRY_SECONDS
})
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class AuthControllerIntegrationTest extends IntegrationTestBase {
    static final int EXPIRY_SECONDS = 900;
    private static final String EMAIL = "ada@example.com";
    private static final String PASSWORD = " full-length test password ";

    private final JdbcTemplate jdbcTemplate;
    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;

    AuthControllerIntegrationTest(JdbcTemplate jdbcTemplate, MockMvc mockMvc, ObjectMapper objectMapper) {
        super(jdbcTemplate);
        this.jdbcTemplate = jdbcTemplate;
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    @Test
    void registrationAndLoginIssueSignedExpiringTokensForTheSameAccount() throws Exception {
        JsonNode registered = expectToken(credentials("/register", "  ADA@Example.com ", PASSWORD), 201);
        long accountId = registered.path("account").path("id").asLong();
        assertThat(accountId).isPositive();
        assertValidToken(registered, accountId);

        assertThat(jdbcTemplate.queryForMap("SELECT email, password_hash FROM account WHERE id = ?", accountId))
                .containsEntry("email", EMAIL)
                .hasEntrySatisfying("password_hash", hash -> assertThat((String) hash)
                        .isNotBlank().doesNotContain(PASSWORD.strip()));

        JsonNode loggedIn = expectToken(credentials("/login", "ADA@example.com", PASSWORD), 200);
        assertThat(loggedIn.path("account")).isEqualTo(registered.path("account"));
        assertValidToken(loggedIn, accountId);
    }

    @Test
    void deletesOnlyTheAuthenticatedAccountAndInvalidatesItsToken() throws Exception {
        JsonNode registered = expectToken(credentials("/register", EMAIL, PASSWORD), 201);
        long accountId = registered.path("account").path("id").asLong();
        String token = registered.path("accessToken").asString();
        long boardId = createBoard("Shared board", "");
        jdbcTemplate.update("INSERT INTO board_access (board_id, account_id, role) VALUES (?, ?, 'EDITOR')", boardId, accountId);

        mockMvc.perform(delete("/api/auth/account").contextPath("/api")
                        .queryParam("accountId", Long.toString(ownerAccountId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForList("SELECT id FROM account", Long.class)).containsExactly(ownerAccountId());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM board_access WHERE account_id = ?", Long.class, accountId)).isZero();
        credentials("/login", EMAIL, PASSWORD).andExpect(status().isUnauthorized());
        deleteAccount(token).andExpect(status().isUnauthorized());
    }

    @Test
    void accountDeletionRequiresAValidBearerToken() throws Exception {
        mockMvc.perform(delete("/api/auth/account").contextPath("/api")).andExpect(status().isUnauthorized());
        deleteAccount("invalid").andExpect(status().isUnauthorized());
        assertThat(jdbcTemplate.queryForList("SELECT id FROM account", Long.class)).containsExactly(ownerAccountId());
    }

    @Test
    void canDeleteAccountAfterDeletingItsBoards() throws Exception {
        JsonNode registered = expectToken(credentials("/register", EMAIL, PASSWORD), 201);
        long accountId = registered.path("account").path("id").asLong();
        String token = registered.path("accessToken").asString();
        long boardId = createOwnedBoard(accountId, "Owned board", "");

        expectProblem(deleteAccount(token), HttpStatus.CONFLICT)
                .andExpect(jsonPath("$.detail").value("Transfer ownership of or delete your boards before deleting your account"));
        assertThat(jdbcTemplate.queryForObject("SELECT account_id FROM board_access WHERE board_id = ? AND role = 'OWNER'", Long.class, boardId))
                .isEqualTo(accountId);
        credentials("/login", EMAIL, PASSWORD).andExpect(status().isOk());

        mockMvc.perform(delete("/api/boards/{id}", boardId).contextPath("/api")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        deleteAccount(token).andExpect(status().isNoContent());
    }

    @Test
    void duplicateEmailReturnsConflictAndPreservesOriginalCredentials() throws Exception {
        credentials("/register", EMAIL, PASSWORD).andExpect(status().isCreated());

        expectProblem(registration(" ADA@EXAMPLE.COM ", "a different password", "second-ada"), HttpStatus.CONFLICT)
                .andExpect(jsonPath("$.detail").value("An account with this email already exists"));

        credentials("/login", EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void wrongPasswordAndUnknownEmailReturnTheSameProblem() throws Exception {
        credentials("/register", EMAIL, PASSWORD).andExpect(status().isCreated());

        String wrongPassword = expectProblem(credentials("/login", EMAIL, PASSWORD.strip()), HttpStatus.UNAUTHORIZED)
                .andExpect(jsonPath("$.detail").value("Invalid email or password"))
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = expectProblem(credentials("/login", "unknown@example.com", PASSWORD),
                HttpStatus.UNAUTHORIZED).andReturn().getResponse().getContentAsString();
        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            /register | {} | email
            /register | {"email":"invalid","password":"test password"} | email
            /register | {"email":"ada@example.com","password":"short","name":"ada"} | password
            /login    | {"email":"ada@example.com","password":" "} | password
            /login    | {"email":"ada@example.com"} | password
            """)
    void invalidCredentialsInputReturnsFieldProblem(String path, String body, String field) throws Exception {
        expectProblem(authRequest(path, body), HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value(field));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            /register | {"email":"ada@example.com","password":123456789}
            /login    | {"email":true,"password":"test password"}
            """)
    void rejectsNonStringCredentials(String path, String body) throws Exception {
        expectProblem(authRequest(path, body), HttpStatus.BAD_REQUEST);
    }

    @Test
    void requiresAStrictUniqueHandleDuringRegistration() throws Exception {
        for (String name : new String[]{"", "ab", "Ada", " ada ", "ad_a", "áda", "a".repeat(33)}) {
            var body = objectMapper.createObjectNode().put("email", EMAIL).put("password", PASSWORD).put("name", name);
            expectProblem(authRequest("/register", body.toString()), HttpStatus.BAD_REQUEST)
                    .andExpect(jsonPath("$.field").value("name"));
        }
        expectProblem(authRequest("/register", """
                {"email":"ada@example.com","password":"test password"}
                """), HttpStatus.BAD_REQUEST).andExpect(jsonPath("$.field").value("name"));

        credentials("/register", EMAIL, PASSWORD).andExpect(status().isCreated());
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM account WHERE email = ?", String.class, EMAIL))
                .isEqualTo("ada");
        expectProblem(credentials("/register", "other@example.com", PASSWORD), HttpStatus.CONFLICT)
                .andExpect(jsonPath("$.field").value("name"));
        credentials("/login", EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void rejectsOverlongPasswords() throws Exception {
        expectProblem(credentials("/register", EMAIL, "x".repeat(1025)), HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value("password"));
    }

    @Test
    void boardsRequireAuthenticationWhenTokenIssuanceIsEnabled() throws Exception {
        mockMvc.perform(get("/api/boards").contextPath("/api"))
                .andExpect(status().isUnauthorized());

        performAsOwner(mockMvc, get("/api/boards").contextPath("/api"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Inbox"));
    }

    private ResultActions credentials(String path, String email, String password) throws Exception {
        if ("/register".equals(path)) {
            return registration(email, password, "ada");
        }
        return authRequest(path, objectMapper.createObjectNode().put("email", email).put("password", password).toString());
    }

    private ResultActions registration(String email, String password, String name) throws Exception {
        return authRequest("/register", objectMapper.createObjectNode()
                .put("email", email).put("password", password).put("name", name).toString());
    }

    private ResultActions deleteAccount(String token) throws Exception {
        return mockMvc.perform(delete("/api/auth/account").contextPath("/api")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions authRequest(String path, String body) throws Exception {
        return mockMvc.perform(post("/api/auth" + path).contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private JsonNode expectToken(ResultActions response, int statusCode) throws Exception {
        String body = response
                .andExpect(status().is(statusCode))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull())
                .andExpect(jsonPath("$.account.email").value(EMAIL))
                .andExpect(jsonPath("$.account.password").doesNotExist())
                .andExpect(jsonPath("$.account.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(EXPIRY_SECONDS))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private void assertValidToken(JsonNode response, long accountId) {
        SecretKeySpec key = new SecretKeySpec(Base64.getDecoder().decode(SIGNING_KEY), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        Jwt token = decoder.decode(response.path("accessToken").asString());

        assertThat(token.getSubject()).isEqualTo(Long.toString(accountId));
        assertThat(token.getClaims()).containsOnlyKeys("sub", "iat", "exp");
        assertThat(token.getExpiresAt()).isAfter(Instant.now());
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofSeconds(EXPIRY_SECONDS));
    }
}
