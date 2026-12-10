
package nl.tijsbeek.integration.controller;

import nl.tijsbeek.dto.request.CreateBoardRequest;
import nl.tijsbeek.dto.request.CreateTaskRequest;
import nl.tijsbeek.dto.response.BoardResponse;
import nl.tijsbeek.entities.Board;
import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.interfaces.services.TokenIssuer;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.auth.signing-key=" + AuthControllerIntegrationTest.SIGNING_KEY)
@IntegrationTest
@AutoConfigureMockMvc
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
public class BoardControllerIntegrationTest extends IntegrationTestBase {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;
    private final TokenIssuer tokenIssuer;

    BoardControllerIntegrationTest(
            JdbcTemplate jdbcTemplate,
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            TokenIssuer tokenIssuer
    ) {
        super(jdbcTemplate);
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.tokenIssuer = tokenIssuer;
    }

    @Test
    public void getFakeBoard_ReturnsNotFound() throws Exception {
        // Act & Assert
        expectProblem(mockMvc.perform(get("/boards/{id}", 0L)), HttpStatus.NOT_FOUND);
    }

    @ParameterizedTest
    @MethodSource("validBoardUpdates")
    void updateBoard_ValidPatch_ReturnsAndPersistsBoard(String body, String title, String description)
            throws Exception {
        long boardId = createBoard("Original title", "Original description");

        mockMvc.perform(patch("/boards/{id}", boardId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(boardId))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.description").value(description));

        mockMvc.perform(get("/boards/{id}", boardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.description").value(description));
    }

    private static Stream<Arguments> validBoardUpdates() {
        return Stream.of(
                Arguments.of("""
                        {"title": "New title", "description": "New description"}
                        """, "New title", "New description"),
                Arguments.of("""
                        {"title": "New title"}
                        """, "New title", "Original description"),
                Arguments.of("""
                        {"description": ""}
                        """, "Original title", ""),
                Arguments.of("{}", "Original title", "Original description")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidBoardUpdates")
    void updateBoard_InvalidPatch_ReturnsBadRequestAndKeepsBoard(String body, String field, String detail)
            throws Exception {
        long boardId = createBoard("Original title", "Original description");

        expectProblem(mockMvc.perform(patch("/boards/{id}", boardId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)), HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value(field))
                .andExpect(jsonPath("$.detail").value(detail));

        mockMvc.perform(get("/boards/{id}", boardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Original title"))
                .andExpect(jsonPath("$.description").value("Original description"));
    }

    private static Stream<Arguments> invalidBoardUpdates() {
        return Stream.of(
                Arguments.of("""
                        {"title": " "}
                        """, "title", "Board title is required"),
                Arguments.of("""
                        {"title": null}
                        """, "title", "Board title is required"),
                Arguments.of("""
                                {"title": "%s"}
                                """.formatted("x".repeat(Board.MAX_TITLE_LENGTH + 1)),
                        "title", "Board title cannot exceed " + Board.MAX_TITLE_LENGTH + " characters"),
                Arguments.of("""
                        {"title": "New title", "description": null}
                        """, "description", "Board description is required")
        );
    }

    @Test
    void updateBoard_UnknownId_ReturnsNotFound() throws Exception {
        expectProblem(mockMvc.perform(patch("/boards/{id}", 0L)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "New title"}
                        """)), HttpStatus.NOT_FOUND);
    }

    @Test
    void createBoard_InvalidDetails_ReturnsBadRequest() throws Exception {
        expectProblem(mockMvc.perform(createBoardRequest(ownerAccountId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "New board", "description": null}
                        """)), HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value("description"))
                .andExpect(jsonPath("$.detail").value("Board description is required"));
    }

    @Test
    void createBoard_BlankTitle_ReturnsFieldError() throws Exception {
        expectProblem(mockMvc.perform(createBoardRequest(ownerAccountId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" ", "description":""}
                                """)),
                HttpStatus.BAD_REQUEST)
                .andExpect(jsonPath("$.field").value("title"))
                .andExpect(jsonPath("$.detail").value("Board title is required"));
    }

    @Test
    void createBoard_PersistsTheAuthenticatedCreatorDespiteAnOwnerInTheRequest() throws Exception {
        long creator = createAccount("creator@example.com");
        mockMvc.perform(createBoardRequest(creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Project","description":"","ownerAccountId":%d}
                                """.formatted(ownerAccountId())))
                .andExpect(status().isCreated());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT owner_account_id FROM board WHERE title = 'Project'", Long.class))
                .isEqualTo(creator);
    }

    @Test
    void createBoard_RequiresAValidBearerToken() throws Exception {
        String body = """
                {"title":"Project","description":""}
                """;
        mockMvc.perform(post("/boards").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/boards").header("Authorization", "Bearer invalid")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(createBoardRequest(Long.MAX_VALUE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM board", Long.class)).isEqualTo(1);
    }

    @Test
    void unassignedBoardAndItsChildrenArePublic() throws Exception {
        long boardId = jdbcTemplate.queryForObject(
                "INSERT INTO board (title, description) VALUES ('Legacy', '') RETURNING id", Long.class);
        long statusId = createStatus(boardId, "To do", 0);
        long taskId = createTask(boardId, "Legacy task", "", statusId);
        long viewId = createView(boardId, "Legacy view", "BOARD", "STATUS", "TITLE", "ASC", 0);

        mockMvc.perform(get("/boards")).andExpect(jsonPath("$[*].id", hasItem((int) boardId)));
        mockMvc.perform(get("/tasks")).andExpect(jsonPath("$[*].id", hasItem((int) taskId)));
        for (String path : new String[]{"/boards/" + boardId, "/tasks/" + taskId, "/board-status/" + statusId,
                "/views/" + viewId}) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
        }
        mockMvc.perform(get("/views/{viewId}/tasks", viewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups[*].items[*].id", hasItem((int) taskId)));
    }

    private MockHttpServletRequestBuilder createBoardRequest(long accountId) {
        return post("/boards").header("Authorization", "Bearer " + tokenIssuer.issue(accountId).value());
    }

    @Test
    public void createBoard_ThenDeleteBoard_GetReturnsNotFound() throws Exception {
        // Arrange
        CreateBoardRequest request = new CreateBoardRequest(
                "BoardOne",
                "Board one for testing"
        );

        // Act & Assert
        MvcResult result = mockMvc.perform(
                        createBoardRequest(ownerAccountId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("BoardOne"))
                .andExpect(jsonPath("$.description").value("Board one for testing"))
                .andReturn();

        BoardResponse createdBoard = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                BoardResponse.class
        );

        long boardId = createdBoard.id();

        mockMvc.perform(delete("/boards/{id}", boardId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/boards/{id}", boardId))
                .andExpect(status().isNotFound());
    }

    @Test
    public void createBoard_ThenGetById_ReturnsBoard() throws Exception {
        // Arrange
        CreateBoardRequest request = new CreateBoardRequest(
                "BoardOne",
                "Board one for testing"
        );

        // Act & Assert
        MvcResult createResult = mockMvc.perform(
                        createBoardRequest(ownerAccountId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("BoardOne"))
                .andExpect(jsonPath("$.description").value("Board one for testing"))
                .andReturn();

        BoardResponse createdBoard = objectMapper.readValue(
                createResult.getResponse().getContentAsString(),
                BoardResponse.class
        );

        long boardId = createdBoard.id();

        mockMvc.perform(get("/boards/{id}", boardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(boardId))
                .andExpect(jsonPath("$.title").value("BoardOne"))
                .andExpect(jsonPath("$.description").value("Board one for testing"));
    }


    @Test
    public void createBoards_ThenGetAll_ReturnsBoards() throws Exception {
        // Arrange
        CreateBoardRequest request1 = new CreateBoardRequest(
                "BoardOne",
                "First board description"
        );

        CreateBoardRequest request2 = new CreateBoardRequest(
                "BoardTwo",
                "Second board description"
        );

        // Create first board
        mockMvc.perform(
                        createBoardRequest(ownerAccountId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request1))
                )
                .andExpect(status().isCreated());

        // Create second board
        mockMvc.perform(
                        createBoardRequest(ownerAccountId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request2))
                )
                .andExpect(status().isCreated());

        // Act & Assert
        mockMvc.perform(get("/boards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", hasSize(3)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder(
                        "Inbox",
                        "BoardOne",
                        "BoardTwo"
                )))
                .andExpect(jsonPath("$[*].description", containsInAnyOrder(
                        "Existing tasks",
                        "First board description",
                        "Second board description"
                )));
    }

    // create boards, add tasks for boards, get tasks and verify or its the right baord
    @Test
    public void createBoards_AddTasks_ReturnsTasksOfSameBoard() throws Exception {
        // Arrange
        CreateBoardRequest requestBoardOne = new CreateBoardRequest(
                "BoardOne",
                "Board one for testing"
        );

        CreateBoardRequest requestBoardTwo = new CreateBoardRequest(
                "BoardTwo",
                "Board two for testing"
        );

        // Act & Assert
        MvcResult createBoardOneResult = mockMvc.perform(
                        createBoardRequest(ownerAccountId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(requestBoardOne))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("BoardOne"))
                .andExpect(jsonPath("$.description").value("Board one for testing"))
                .andReturn();

        MvcResult createBoardTwoResult = mockMvc.perform(
                        createBoardRequest(ownerAccountId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(requestBoardTwo))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("BoardTwo"))
                .andExpect(jsonPath("$.description").value("Board two for testing"))
                .andReturn();

        long boardOneId = objectMapper.readValue(
                createBoardOneResult.getResponse().getContentAsString(),
                BoardResponse.class
        ).id();

        long boardTwoId = objectMapper.readValue(
                createBoardTwoResult.getResponse().getContentAsString(),
                BoardResponse.class
        ).id();

        long unfinishedId = createStatus(boardOneId, "unfinished", 0);
        long finishedId = createStatus(boardTwoId, "finished", 0);

        CreateTaskRequest requestTaskOne = new CreateTaskRequest(
                "Task 1",
                boardOneId,
                "First task description",
                null,
                unfinishedId
        );

        CreateTaskRequest requestTaskTwo = new CreateTaskRequest(
                "Task 2",
                boardTwoId,
                "Second task description",
                null,
                finishedId
        );


        // Create first task
        mockMvc.perform(
                        post("/tasks")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(requestTaskOne))
                )
                .andExpect(status().isCreated());

        // Create second task
        mockMvc.perform(
                        post("/tasks")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(requestTaskTwo))
                )
                .andExpect(status().isCreated());

        mockMvc.perform(get("/boards/{id}/tasks", boardOneId, boardTwoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))

                // Verify first task, of board one
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].boardId").value(boardOneId))
                .andExpect(jsonPath("$[0].title").value("Task 1"))
                .andExpect(jsonPath("$[0].description").value("First task description"))
                .andExpect(jsonPath("$[0].status.id").value(unfinishedId))
                .andExpect(jsonPath("$[0].status.name").value("unfinished"))
                .andExpect(jsonPath("$[0].createdAt").isNotEmpty());
    }

    @Test
    void getBoardViews_ReturnsOnlyRequestedBoardsViewsInOrder() throws Exception {
        // Arrange
        long otherBoardId = createBoard("Other board", "");
        createView(otherBoardId, "Other board view", 0);
        long lastId = createView(1L, "Last view", 9);
        long firstId = createView(1L, "First view", 2);
        long secondId = createView(1L, "Second view", 2);

        // Act & Assert
        mockMvc.perform(get("/boards/{id}/views", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", contains((int) firstId, (int) secondId, (int) lastId)))
                .andExpect(jsonPath("$[*].name", contains("First view", "Second view", "Last view")))
                .andExpect(jsonPath("$[*].boardId", contains(1, 1, 1)))
                .andExpect(jsonPath("$[*].position", contains(2, 2, 9)))
                .andExpect(jsonPath("$[0].type").value("BOARD"))
                .andExpect(jsonPath("$[0].groupBy").value("STATUS"))
                .andExpect(jsonPath("$[0].sortBy").value("CREATED_AT"))
                .andExpect(jsonPath("$[0].sortDirection").value("DESC"));
    }

    private long createView(long boardId, String name, int position) {
        return createView(boardId, name, "BOARD", "STATUS", "CREATED_AT", "DESC", position);
    }
}
