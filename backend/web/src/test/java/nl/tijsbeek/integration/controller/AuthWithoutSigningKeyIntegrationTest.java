package nl.tijsbeek.integration.controller;

import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.auth.signing-key=",
        "app.auth.github.client-id=",
        "app.auth.github.frontend-callback-uri=http://localhost:5173/auth/github/callback"
})
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class AuthWithoutSigningKeyIntegrationTest extends IntegrationTestBase {
    private final JdbcTemplate jdbcTemplate;
    private final MockMvc mockMvc;

    AuthWithoutSigningKeyIntegrationTest(JdbcTemplate jdbcTemplate, MockMvc mockMvc) {
        super(jdbcTemplate);
        this.jdbcTemplate = jdbcTemplate;
        this.mockMvc = mockMvc;
    }

    @Test
    void redirectsWithAnActionableErrorWhenGitHubIsNotConfigured() throws Exception {
        mockMvc.perform(get("/api/oauth2/authorization/github").contextPath("/api"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("http://localhost:5173/auth/github/callback#error=github_unavailable"));
    }

    @Test
    void authIsUnavailableWithoutAKeyAndBoardAccessIsDenied() throws Exception {
        String body = """
                {"email":"ada@example.com","password":"test password"}
                """;
        for (String endpoint : new String[]{"/api/auth/register", "/api/auth/login"}) {
            expectProblem(mockMvc.perform(post(endpoint).contextPath("/api")
                            .contentType(MediaType.APPLICATION_JSON).content(endpoint.endsWith("/register")
                                    ? body.replace("{", "{\"name\":\"ada\",") : body)), HttpStatus.SERVICE_UNAVAILABLE)
                    .andExpect(jsonPath("$.detail").value("Authentication is temporarily unavailable"));
        }
        assertThat(jdbcTemplate.queryForList("SELECT id FROM account", Long.class))
                .containsExactly(ownerAccountId());

        mockMvc.perform(get("/api/boards").contextPath("/api"))
                .andExpect(status().isUnauthorized());
    }
}
