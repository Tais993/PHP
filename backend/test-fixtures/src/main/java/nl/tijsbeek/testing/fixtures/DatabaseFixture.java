package nl.tijsbeek.testing.fixtures;

import nl.tijsbeek.testing.PostgreSqlTestContainer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

public abstract class DatabaseFixture {

    private static final String OWNER_EMAIL = "board-owner@example.com";
    private static final String PASSWORD_HASH = "unused-test-password-hash";

    private final JdbcTemplate jdbcTemplate;
    private long ownerAccountId;

    protected DatabaseFixture(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        PostgreSQLContainer postgres = PostgreSqlTestContainer.getInstance();
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute(
                "TRUNCATE TABLE task, board, account RESTART IDENTITY CASCADE"
        );

        ownerAccountId = insertAccount(jdbcTemplate, OWNER_EMAIL);
        jdbcTemplate.update(
                "INSERT INTO board (title, description, owner_account_id) VALUES (?, ?, ?)",
                "Inbox",
                "Existing tasks",
                ownerAccountId
        );
    }

    protected long ownerAccountId() {
        return ownerAccountId;
    }

    protected long createAccount(String email) {
        return insertAccount(jdbcTemplate, email);
    }

    private static long insertAccount(JdbcTemplate jdbcTemplate, String email) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO account (email, password_hash) VALUES (?, ?) RETURNING id",
                Long.class, email, PASSWORD_HASH);
    }
}
