package nl.tijsbeek.integration.controller;

import nl.tijsbeek.dto.request.CreateStatusRequest;
import nl.tijsbeek.dto.request.ReorderBoardStatusesRequest;
import nl.tijsbeek.dto.response.StatusResponse;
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
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.auth.signing-key=" + IntegrationTestBase.SIGNING_KEY)
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class BoardStatusControllerIntegrationTest extends IntegrationTestBase {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;

    BoardStatusControllerIntegrationTest(JdbcTemplate jdbcTemplate, MockMvc mockMvc, ObjectMapper objectMapper) {
        super(jdbcTemplate);
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    @Test
    void createStatus_ThenGetById_ReturnsPersistedStatus() throws Exception {
        long boardId = createBoard("Project", "");
        CreateStatusRequest request = new CreateStatusRequest(boardId, "In progress", 2);

        MvcResult result = performAsOwner(mockMvc, post("/board-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.name").value("In progress"))
                .andExpect(jsonPath("$.position").value(2))
                .andReturn();

        long statusId = objectMapper.readValue(result.getResponse().getContentAsString(), StatusResponse.class).id();
        expectStatus(statusId, boardId, "In progress", 2);
    }

    @Test
    void getStatus_UnknownId_ReturnsNotFound() throws Exception {
        expectProblem(performAsOwner(mockMvc, get("/board-status/{id}", 0L)), HttpStatus.NOT_FOUND);
    }

    @Test
    void updateStatus_TitleOnly_PersistsNameAndKeepsPosition() throws Exception {
        long boardId = createBoard("Project", "");
        long statusId = createStatus(boardId, "Todo", 2);

        performAsOwner(mockMvc, patch("/board-status/{id}", statusId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "In progress"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(statusId))
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.name").value("In progress"))
                .andExpect(jsonPath("$.position").value(2));

        expectStatus(statusId, boardId, "In progress", 2);
    }

    @Test
    void createStatus_NegativePosition_ReturnsFieldError() throws Exception {
        expectProblem(performAsOwner(mockMvc, post("/board-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"boardId":1, "name":"To do", "position":-1}
                                """)),
                HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value("position"));
    }

    @Test
    void updateStatus_BlankTitle_ReportsNameAndKeepsStoredValue() throws Exception {
        long statusId = createStatus(1L, "To do", 2);

        expectProblem(performAsOwner(mockMvc, patch("/board-status/{id}", statusId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" "}
                                """)),
                HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value("name"))
                .andExpect(jsonPath("$.detail").value("Board status name is required"));

        expectStatus(statusId, 1L, "To do", 2);
    }

    @Test
    void updateStatus_UnknownId_ReturnsNotFound() throws Exception {
        expectProblem(performAsOwner(mockMvc, patch("/board-status/{id}", 0L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Updated"}
                                """)),
                HttpStatus.NOT_FOUND);
    }

    @Test
    void reorderStatuses_UpdatesAllPositionsInRequestedOrder() throws Exception {
        // Arrange
        long boardId = createBoard("Project", "");
        long first = createStatus(boardId, "Todo", 4);
        long second = createStatus(boardId, "Doing", 4);
        long third = createStatus(boardId, "Done", 10);
        ReorderBoardStatusesRequest request = new ReorderBoardStatusesRequest(List.of(third, first, second));

        // Act & Assert
        performAsOwner(mockMvc, put("/boards/{boardId}/status-order", boardId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(third))
                .andExpect(jsonPath("$[0].position").value(0))
                .andExpect(jsonPath("$[1].id").value(first))
                .andExpect(jsonPath("$[1].position").value(1))
                .andExpect(jsonPath("$[2].id").value(second))
                .andExpect(jsonPath("$[2].position").value(2));

        expectStatus(third, boardId, "Done", 0);
        expectStatus(first, boardId, "Todo", 1);
        expectStatus(second, boardId, "Doing", 2);
    }

    @Test
    void reorderStatuses_UpdatesViewAndKeepsTasksAssigned() throws Exception {
        // Arrange
        long boardId = createBoard("Project", "");
        long todoId = createStatus(boardId, "Todo", 0);
        long doneId = createStatus(boardId, "Done", 1);
        long todoTaskId = createTask(boardId, "Todo task", "Description", todoId);
        long doneTaskId = createTask(boardId, "Done task", "Description", doneId);
        long viewId = createView(boardId, "Board", "BOARD", "STATUS", "TITLE", "ASC", 0);
        long otherBoardId = createBoard("Other", "");
        long otherStatusId = createStatus(otherBoardId, "Other status", 8);
        ReorderBoardStatusesRequest request = new ReorderBoardStatusesRequest(List.of(doneId, todoId));
        String todoGroupPath = "$.groups['" + todoId + "']";
        String doneGroupPath = "$.groups['" + doneId + "']";

        // Act & Assert
        performAsOwner(mockMvc, put("/boards/{boardId}/status-order", boardId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        performAsOwner(mockMvc, get("/views/{id}/tasks", viewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath(doneGroupPath + ".position").value(0))
                .andExpect(jsonPath(doneGroupPath + ".items[0].id").value(doneTaskId))
                .andExpect(jsonPath(doneGroupPath + ".items[0].status.id").value(doneId))
                .andExpect(jsonPath(todoGroupPath + ".position").value(1))
                .andExpect(jsonPath(todoGroupPath + ".items[0].id").value(todoTaskId))
                .andExpect(jsonPath(todoGroupPath + ".items[0].status.id").value(todoId));
        expectStatus(otherStatusId, otherBoardId, "Other status", 8);
    }

    @Test
    void reorderStatuses_SameOrderTwice_LeavesOrderUnchanged() throws Exception {
        // Arrange
        long boardId = createBoard("Project", "");
        long todoId = createStatus(boardId, "Todo", 0);
        long doneId = createStatus(boardId, "Done", 1);
        ReorderBoardStatusesRequest request = new ReorderBoardStatusesRequest(List.of(doneId, todoId));

        // Act & Assert
        performAsOwner(mockMvc, put("/boards/{boardId}/status-order", boardId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        performAsOwner(mockMvc, put("/boards/{boardId}/status-order", boardId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(doneId))
                .andExpect(jsonPath("$[0].position").value(0))
                .andExpect(jsonPath("$[1].id").value(todoId))
                .andExpect(jsonPath("$[1].position").value(1));

        expectStatus(doneId, boardId, "Done", 0);
        expectStatus(todoId, boardId, "Todo", 1);
    }

    @Test
    void reorderStatuses_InvalidListsDoNotChangePositions() throws Exception {
        long boardId = createBoard("Project", "");
        long first = createStatus(boardId, "Todo", 3);
        long second = createStatus(boardId, "Done", 7);
        long otherBoardId = createBoard("Other", "");
        long other = createStatus(otherBoardId, "Other", 5);

        for (String body : new String[] {
                "{\"statusIds\":[%d]}".formatted(first),
                "{\"statusIds\":[%d,%d]}".formatted(first, first),
                "{\"statusIds\":[%d,%d]}".formatted(first, other),
                "{\"statusIds\":[%d,%d]}".formatted(first, Long.MAX_VALUE),
                "{\"statusIds\":[%d,null]}".formatted(first),
                "{\"statusIds\":null}",
                "{}"
        }) {
            expectProblem(performAsOwner(mockMvc, put("/boards/{boardId}/status-order", boardId)
                    .contentType(MediaType.APPLICATION_JSON).content(body)), HttpStatus.BAD_REQUEST);
        }
        expectStatus(first, boardId, "Todo", 3);
        expectStatus(second, boardId, "Done", 7);
        expectStatus(other, otherBoardId, "Other", 5);
    }

    @Test
    void reorderStatuses_EmptyBoardAndUnknownBoard() throws Exception {
        long boardId = createBoard("Empty", "");
        performAsOwner(mockMvc, put("/boards/{boardId}/status-order", boardId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"statusIds\":[]}"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        expectProblem(performAsOwner(mockMvc, put("/boards/{boardId}/status-order", 0L)
                .contentType(MediaType.APPLICATION_JSON).content("{\"statusIds\":[]}")), HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteStatus_ThenGetById_ReturnsNotFound() throws Exception {
        long boardId = createBoard("Project", "");
        long statusId = createStatus(boardId, "Todo", 2);

        expectStatus(statusId, boardId, "Todo", 2);

        performAsOwner(mockMvc, delete("/board-status/{id}", statusId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        performAsOwner(mockMvc, get("/board-status/{id}", statusId))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteStatus_ClearsTasksStatusAndKeepsOtherTasksUnchanged() throws Exception {
        // Arrange
        long boardId = createBoard("Project", "");
        long statusId = createStatus(boardId, "Todo", 0);
        long otherStatusId = createStatus(boardId, "Done", 1);
        long taskId = createTask(boardId, "Task", "Description", statusId);
        long otherTaskId = createTask(boardId, "Other", "Description", otherStatusId);

        // Act & Assert
        performAsOwner(mockMvc, delete("/board-status/{id}", statusId))
                .andExpect(status().isNoContent());

        performAsOwner(mockMvc, get("/tasks/{id}", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.title").value("Task"))
                .andExpect(jsonPath("$.status").doesNotExist());
        performAsOwner(mockMvc, get("/tasks/{id}", otherTaskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status.id").value(otherStatusId));
        expectStatus(otherStatusId, boardId, "Done", 1);
    }

    private void expectStatus(long statusId, long boardId, String name, int position) throws Exception {
        performAsOwner(mockMvc, get("/board-status/{id}", statusId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(statusId))
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.position").value(position));
    }
}
