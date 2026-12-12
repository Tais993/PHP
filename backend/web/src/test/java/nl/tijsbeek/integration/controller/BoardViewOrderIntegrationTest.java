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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.auth.signing-key=" + IntegrationTestBase.SIGNING_KEY)
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class BoardViewOrderIntegrationTest extends IntegrationTestBase {
    private final MockMvc mockMvc;
    private final JdbcTemplate jdbcTemplate;

    BoardViewOrderIntegrationTest(JdbcTemplate jdbcTemplate, MockMvc mockMvc) {
        super(jdbcTemplate);
        this.jdbcTemplate = jdbcTemplate;
        this.mockMvc = mockMvc;
    }

    @Test
    void reorderViews_PersistsOrderAndPreservesViewSettings() throws Exception {
        long boardId = createBoard("Project", "");
        long first = createView(boardId, "First", "BOARD", "STATUS", "CREATED_AT", "DESC", 4);
        long second = createView(boardId, "Second", "TABLE", "STATUS", "TITLE", "ASC", 4);
        long third = createView(boardId, "Third", "BOARD", "STATUS", "TITLE", "ASC", 10);
        long otherBoard = createBoard("Other", "");
        long other = createView(otherBoard, "Other", "BOARD", "STATUS", "TITLE", "ASC", 8);
        jdbcTemplate.update("UPDATE board_view SET filter_rules = CAST(? AS jsonb) WHERE id = ?",
                "[{\"field\":\"DUE_DATE\",\"operator\":\"IS_NOT_NULL\",\"values\":[]}]", first);
        String body = "{\"viewIds\":[%d,%d,%d]}".formatted(third, first, second);

        for (int i = 0; i < 2; i++) {
            performAsOwner(mockMvc, put("/boards/{boardId}/view-order", boardId)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(third))
                    .andExpect(jsonPath("$[0].position").value(0))
                    .andExpect(jsonPath("$[1].id").value(first))
                    .andExpect(jsonPath("$[1].position").value(1))
                    .andExpect(jsonPath("$[1].name").value("First"))
                    .andExpect(jsonPath("$[1].sortBy").value("CREATED_AT"))
                    .andExpect(jsonPath("$[1].sortDirection").value("DESC"))
                    .andExpect(jsonPath("$[1].filterRules[0].field").value("DUE_DATE"))
                    .andExpect(jsonPath("$[2].id").value(second))
                    .andExpect(jsonPath("$[2].position").value(2));
        }

        performAsOwner(mockMvc, get("/boards/{boardId}/views", boardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(third))
                .andExpect(jsonPath("$[1].id").value(first))
                .andExpect(jsonPath("$[1].filterRules[0].field").value("DUE_DATE"))
                .andExpect(jsonPath("$[2].id").value(second));
        performAsOwner(mockMvc, get("/views/{viewId}", other))
                .andExpect(status().isOk()).andExpect(jsonPath("$.position").value(8));
    }

    @Test
    void reorderViews_InvalidListsLeavePositionsUnchanged() throws Exception {
        long boardId = createBoard("Project", "");
        long first = createView(boardId, "First", "BOARD", "STATUS", "TITLE", "ASC", 3);
        long second = createView(boardId, "Second", "BOARD", "STATUS", "TITLE", "ASC", 7);
        long otherBoard = createBoard("Other", "");
        long other = createView(otherBoard, "Other", "BOARD", "STATUS", "TITLE", "ASC", 5);

        for (String body : new String[]{
                "{\"viewIds\":[%d]}".formatted(first),
                "{\"viewIds\":[%d,%d]}".formatted(first, first),
                "{\"viewIds\":[%d,%d]}".formatted(first, other),
                "{\"viewIds\":[%d,%d]}".formatted(first, Long.MAX_VALUE),
                "{\"viewIds\":[%d,null]}".formatted(first),
                "{\"viewIds\":null}", "{}"
        }) {
            expectProblem(performAsOwner(mockMvc, put("/boards/{boardId}/view-order", boardId)
                    .contentType(MediaType.APPLICATION_JSON).content(body)), HttpStatus.BAD_REQUEST);
        }
        performAsOwner(mockMvc, get("/boards/{boardId}/views", boardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(first)).andExpect(jsonPath("$[0].position").value(3))
                .andExpect(jsonPath("$[1].id").value(second)).andExpect(jsonPath("$[1].position").value(7));
        performAsOwner(mockMvc, get("/views/{viewId}", other))
                .andExpect(status().isOk()).andExpect(jsonPath("$.position").value(5));
    }

    @Test
    void reorderViews_EmptyAndUnknownBoard() throws Exception {
        long boardId = createBoard("Empty", "");
        performAsOwner(mockMvc, put("/boards/{boardId}/view-order", boardId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"viewIds\":[]}"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        expectProblem(performAsOwner(mockMvc, put("/boards/{boardId}/view-order", 0L)
                .contentType(MediaType.APPLICATION_JSON).content("{\"viewIds\":[]}")), HttpStatus.NOT_FOUND);
    }
}
