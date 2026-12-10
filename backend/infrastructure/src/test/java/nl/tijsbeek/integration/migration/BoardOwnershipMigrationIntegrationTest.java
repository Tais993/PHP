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
class BoardOwnershipMigrationIntegrationTest {

    @Test
    void migrate_PreservesLegacyBoardsWithoutProvisioningAnAccount() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")) {
            postgres.start();
            DriverManagerDataSource dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()
            );
            JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
            Flyway.configure().dataSource(dataSource).target("10").load().migrate();
            jdbcTemplate.update("INSERT INTO board (title, description) VALUES ('Existing project', '')");

            Flyway.configure().dataSource(dataSource).target("11").load().migrate();

            assertThat(jdbcTemplate.queryForList(
                    "SELECT title FROM board WHERE owner_account_id IS NULL ORDER BY id", String.class))
                    .containsExactly("Inbox", "Existing project");
            assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM account", Long.class)).isZero();
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "INSERT INTO board (title, description, owner_account_id) VALUES ('New', '', ?)", Long.MAX_VALUE))
                    .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("board_owner_account_id_fkey");
        }
    }
}
