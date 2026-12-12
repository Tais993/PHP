package nl.tijsbeek.integration.migration;

import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class BoardRoleMigrationIntegrationTest {

    @Test
    void backfillsOwnersAndMembersAndPreservesUnassignedBoards() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")) {
            postgres.start();
            var dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            var jdbc = new JdbcTemplate(dataSource);
            Flyway.configure().dataSource(dataSource).target("11").load().migrate();

            jdbc.update("INSERT INTO account (id, email, password_hash) OVERRIDING SYSTEM VALUE VALUES (10, 'owner@example.com', 'unused'),"
                    + " (20, 'member@example.com', 'unused')");
            jdbc.update("INSERT INTO board (id, title, description, owner_account_id) OVERRIDING SYSTEM VALUE VALUES (10, 'Owned', '', 10),"
                    + " (20, 'Member only', '', NULL)");
            jdbc.update("INSERT INTO board_member (board_id, account_id) VALUES (10, 10), (10, 20), (20, 20)");

            Flyway.configure().dataSource(dataSource).load().migrate();

            assertThat(jdbc.queryForList("""
                    SELECT board_id || ':' || account_id || ':' || role FROM board_access ORDER BY board_id, account_id
                    """, String.class)).containsExactly("10:10:OWNER", "10:20:EDITOR", "20:20:EDITOR");
            assertThat(jdbc.queryForList("""
                    SELECT title FROM board WHERE NOT EXISTS (SELECT 1 FROM board_access WHERE board_id = board.id)
                    """, String.class)).containsExactly("Inbox");

            jdbc.update("UPDATE board_access SET role = 'VIEWER' WHERE board_id = 10 AND account_id = 20");
            assertThat(jdbc.queryForObject("SELECT role FROM board_access WHERE board_id = 10 AND account_id = 20",
                    String.class)).isEqualTo("VIEWER");
            assertThatThrownBy(() -> jdbc.update("UPDATE board_access SET role = 'ADMIN'"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    }
}
