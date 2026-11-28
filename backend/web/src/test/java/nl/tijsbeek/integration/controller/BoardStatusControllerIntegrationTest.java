package nl.tijsbeek.integration.controller;

import nl.tijsbeek.dto.request.CreateStatusRequest;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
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

        MvcResult result = mockMvc.perform(post("/board-status")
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
        expectProblem(mockMvc.perform(get("/board-status/{id}", 0L)), HttpStatus.NOT_FOUND);
    }

    @Test
    void updateStatus_TitleOnly_PersistsNameAndKeepsPosition() throws Exception {
        long boardId = createBoard("Project", "");
        long statusId = createStatus(boardId, "Todo", 2);

        mockMvc.perform(patch("/board-status/{id}", statusId)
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
    void updateStatus_PositionOnly_PersistsPositionAndKeepsName() throws Exception {
        long boardId = createBoard("Project", "");
        long statusId = createStatus(boardId, "Todo", 2);

        mockMvc.perform(patch("/board-status/{id}", statusId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"position": 0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(statusId))
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.name").value("Todo"))
                .andExpect(jsonPath("$.position").value(0));

        expectStatus(statusId, boardId, "Todo", 0);
    }

    @Test
    void updateStatus_UnknownId_ReturnsNotFound() throws Exception {
        expectProblem(mockMvc.perform(patch("/board-status/{id}", 0L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"position": 2}
                                """)),
                HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteStatus_ThenGetById_ReturnsNotFound() throws Exception {
        long boardId = createBoard("Project", "");
        long statusId = createStatus(boardId, "Todo", 2);

        expectStatus(statusId, boardId, "Todo", 2);

        mockMvc.perform(delete("/board-status/{id}", statusId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/board-status/{id}", statusId))
                .andExpect(status().isNotFound());
    }

    private void expectStatus(long statusId, long boardId, String name, int position) throws Exception {
        mockMvc.perform(get("/board-status/{id}", statusId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(statusId))
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.position").value(position));
    }
}
