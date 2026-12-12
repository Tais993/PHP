package nl.tijsbeek.integration.controller;

import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.security.JwtSigningKey;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.auth.signing-key=" + IntegrationTestBase.SIGNING_KEY,
        "app.cors.allowed-origins=https://frontend.example"
})
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class BoardAccessIntegrationTest extends IntegrationTestBase {

    private final JdbcTemplate jdbcTemplate;
    private final MockMvc mockMvc;

    BoardAccessIntegrationTest(JdbcTemplate jdbcTemplate, MockMvc mockMvc) {
        super(jdbcTemplate);
        this.jdbcTemplate = jdbcTemplate;
        this.mockMvc = mockMvc;
    }

    @Test
    void rejectsAnonymousRequestsAcrossTheDataApiAndAllowsCorsPreflight() throws Exception {
        for (var request : List.of(get("/api/boards"), delete("/api/boards/1"),
                get("/api/tasks"), post("/api/tasks"), get("/api/board-status/1"), get("/api/views/1/tasks"))) {
            expectProblem(mockMvc.perform(request.contextPath("/api")
                            .header(HttpHeaders.ORIGIN, "https://frontend.example")), HttpStatus.UNAUTHORIZED)
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://frontend.example"));
        }

        mockMvc.perform(options("/api/boards/1").contextPath("/api")
                        .header(HttpHeaders.ORIGIN, "https://frontend.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://frontend.example"));
    }

    @Test
    void rejectsExpiredTokensOnProtectedReads() throws Exception {
        var encoder = NimbusJwtEncoder.withSecretKey(JwtSigningKey.decode(SIGNING_KEY))
                .algorithm(MacAlgorithm.HS256)
                .build();
        var claims = JwtClaimsSet.builder()
                .subject(Long.toString(ownerAccountId()))
                .issuedAt(Instant.now().minusSeconds(120))
                .expiresAt(Instant.now().minusSeconds(1))
                .build();
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        expectProblem(mockMvc.perform(get("/boards").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)),
                HttpStatus.UNAUTHORIZED);
    }

    @Test
    void listsOnlyOwnedAndSharedBoardsAndTheirTasks() throws Exception {
        long accountId = createAccount("member@example.com");
        long shared = createBoard("Shared", "");
        long sharedTask = createTask(shared, "Shared task", "", null);
        createTask(1L, "Owner's private task", "", null);
        long owned = createOwnedBoard(accountId, "Owned", "");
        long ownedTask = createTask(owned, "Owned task", "", null);

        mockMvc.perform(asAccount(get("/boards"), accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains((int) owned)));
        mockMvc.perform(asAccount(get("/tasks"), accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains((int) ownedTask)));

        addMember(shared, accountId);

        mockMvc.perform(asAccount(get("/boards"), accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) shared, (int) owned)));
        mockMvc.perform(asAccount(get("/tasks"), accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) sharedTask, (int) ownedTask)));
    }

    @Test
    void hidesBoardAndChildResourcesFromUnrelatedAccounts() throws Exception {
        long outsider = createAccount("outsider@example.com");
        long boardId = createBoard("Private", "");
        long statusId = createStatus(boardId, "To do", 0);
        long taskId = createTask(boardId, "Private task", "", statusId);
        long viewId = createView(boardId, "Private view", "BOARD", "STATUS", "TITLE", "ASC", 0);

        for (var request : List.of(
                get("/boards/{id}", boardId), json(patch("/boards/{id}", boardId), "{\"title\":\"Changed\"}"),
                delete("/boards/{id}", boardId), get("/boards/{id}/tasks", boardId),
                get("/boards/{id}/status", boardId), get("/boards/{id}/views", boardId),
                json(put("/boards/{id}/status-order", boardId), "{\"statusIds\":[%d]}".formatted(statusId)),
                json(put("/boards/{id}/view-order", boardId), "{\"viewIds\":[%d]}".formatted(viewId)),
                get("/tasks/{id}", taskId), json(patch("/tasks/{id}", taskId), "{\"title\":\"Changed\"}"),
                delete("/tasks/{id}", taskId),
                json(post("/tasks"), "{\"boardId\":%d,\"title\":\"New\",\"description\":\"\"}".formatted(boardId)),
                json(post("/tasks"), "{\"title\":\"Uses default board\",\"description\":\"\"}"),
                get("/board-status/{id}", statusId),
                json(patch("/board-status/{id}", statusId), "{\"title\":\"Changed\"}"),
                delete("/board-status/{id}", statusId),
                json(post("/board-status"), "{\"boardId\":%d,\"name\":\"New\",\"position\":1}".formatted(boardId)),
                get("/views/{id}", viewId), get("/views/{id}/tasks", viewId),
                json(post("/views"), """
                        {"boardId":%d,"name":"New","type":"BOARD","groupBy":"STATUS","sortBy":"TITLE",
                         "sortDirection":"ASC","position":1}
                        """.formatted(boardId)),
                json(post("/views/{id}/details", viewId), "{\"name\":\"Changed\"}"),
                post("/views/{id}/duplicate", viewId).contentType(MediaType.TEXT_PLAIN).content("Copy"),
                json(put("/views/{id}/filter-rules", viewId), "{\"filterRules\":[]}"),
                json(put("/views/{id}/sorting", viewId), "{\"sortBy\":\"TITLE\",\"sortDirection\":\"DESC\"}"))) {
            expectProblem(mockMvc.perform(asAccount(request, outsider)), HttpStatus.NOT_FOUND);
        }

        performAsOwner(mockMvc, get("/boards/{id}", boardId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Private"));
        performAsOwner(mockMvc, get("/boards/{id}/tasks", boardId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].title", contains("Private task")));
        performAsOwner(mockMvc, get("/boards/{id}/status", boardId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].name", contains("To do")));
        performAsOwner(mockMvc, get("/boards/{id}/views", boardId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].name", contains("Private view")));
    }

    @Test
    void membersCanCollaborateUntilRemovedAndOnlyTheOwnerCanDelete() throws Exception {
        long member = createAccount("member@example.com");
        long boardId = createBoard("Shared", "");
        long statusId = createStatus(boardId, "To do", 0);
        long taskId = createTask(boardId, "Task", "", statusId);
        long viewId = createView(boardId, "View", "BOARD", "STATUS", "TITLE", "ASC", 0);
        addMember(boardId, member);

        mockMvc.perform(asAccount(get("/views/{id}/tasks", viewId), member))
                .andExpect(status().isOk());
        mockMvc.perform(asAccount(json(patch("/boards/{id}", boardId), "{\"title\":\"Updated\"}"), member))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated"));
        mockMvc.perform(asAccount(json(patch("/tasks/{id}", taskId), "{\"title\":\"Updated task\"}"), member))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Updated task"));
        mockMvc.perform(asAccount(json(patch("/board-status/{id}", statusId), "{\"title\":\"In progress\"}"), member))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("In progress"));
        mockMvc.perform(asAccount(json(post("/views/{id}/details", viewId), "{\"name\":\"Updated view\"}"), member))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated view"));

        expectProblem(mockMvc.perform(asAccount(delete("/boards/{id}", boardId), member)), HttpStatus.FORBIDDEN);
        jdbcTemplate.update("DELETE FROM board_access WHERE board_id = ? AND account_id = ?", boardId, member);
        expectProblem(mockMvc.perform(asAccount(get("/boards/{id}", boardId), member)), HttpStatus.NOT_FOUND);
        expectProblem(mockMvc.perform(asAccount(get("/tasks/{id}", taskId), member)), HttpStatus.NOT_FOUND);

        performAsOwner(mockMvc, delete("/boards/{id}", boardId)).andExpect(status().isNoContent());
    }

    @Test
    void unassignedLegacyBoardsAreHiddenFromRegisteredAccounts() throws Exception {
        long boardId = jdbcTemplate.queryForObject(
                "INSERT INTO board (title, description) VALUES ('Legacy', '') RETURNING id", Long.class);
        long taskId = createTask(boardId, "Legacy task", "", null);

        performAsOwner(mockMvc, get("/boards"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].title", contains("Inbox")));
        performAsOwner(mockMvc, get("/tasks"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        expectProblem(performAsOwner(mockMvc, get("/boards/{id}", boardId)), HttpStatus.NOT_FOUND);
        expectProblem(performAsOwner(mockMvc, get("/tasks/{id}", taskId)), HttpStatus.NOT_FOUND);
    }

    @Test
    void viewersCanReadButCannotChangeBoardResources() throws Exception {
        long viewer = createAccount("viewer@example.com");
        long boardId = createBoard("Shared", "");
        long statusId = createStatus(boardId, "To do", 0);
        long taskId = createTask(boardId, "Task", "", statusId);
        long viewId = createView(boardId, "View", "BOARD", "STATUS", "TITLE", "ASC", 0);
        jdbcTemplate.update("INSERT INTO board_access (board_id, account_id, role) VALUES (?, ?, 'VIEWER')",
                boardId, viewer);

        mockMvc.perform(asAccount(get("/boards/{id}", boardId), viewer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("VIEWER"));
        for (var request : List.of(get("/boards/{id}/tasks", boardId),
                get("/boards/{id}/status", boardId), get("/boards/{id}/views", boardId),
                get("/tasks/{id}", taskId), get("/board-status/{id}", statusId),
                get("/views/{id}", viewId), get("/views/{id}/tasks", viewId))) {
            mockMvc.perform(asAccount(request, viewer)).andExpect(status().isOk());
        }

        for (var request : List.of(
                json(patch("/boards/{id}", boardId), "{\"title\":\"Changed\"}"), delete("/boards/{id}", boardId),
                json(post("/tasks"), "{\"boardId\":%d,\"title\":\"New\",\"description\":\"\"}".formatted(boardId)),
                json(patch("/tasks/{id}", taskId), "{\"title\":\"Changed\"}"), delete("/tasks/{id}", taskId),
                json(post("/board-status"), "{\"boardId\":%d,\"name\":\"New\",\"position\":1}".formatted(boardId)),
                json(patch("/board-status/{id}", statusId), "{\"title\":\"Changed\"}"),
                delete("/board-status/{id}", statusId),
                json(put("/boards/{id}/status-order", boardId), "{\"statusIds\":[%d]}".formatted(statusId)),
                json(put("/boards/{id}/view-order", boardId), "{\"viewIds\":[%d]}".formatted(viewId)),
                json(post("/views"), """
                        {"boardId":%d,"name":"New","type":"BOARD","groupBy":"STATUS","sortBy":"TITLE",
                         "sortDirection":"ASC","position":1}
                        """.formatted(boardId)),
                json(post("/views/{id}/details", viewId), "{\"name\":\"Changed\"}"),
                post("/views/{id}/duplicate", viewId).contentType(MediaType.TEXT_PLAIN).content("Copy"),
                json(put("/views/{id}/filter-rules", viewId), "{\"filterRules\":[]}"),
                json(put("/views/{id}/sorting", viewId), "{\"sortBy\":\"TITLE\",\"sortDirection\":\"DESC\"}"))) {
            expectProblem(mockMvc.perform(asAccount(request, viewer)), HttpStatus.FORBIDDEN);
        }
    }

    private void addMember(long boardId, long accountId) {
        jdbcTemplate.update("INSERT INTO board_access (board_id, account_id, role) VALUES (?, ?, 'EDITOR')", boardId, accountId);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
