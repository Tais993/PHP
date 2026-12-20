package nl.tijsbeek.integration.migration;

import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class ExternalIdentityMigrationIntegrationTest {

    @Test
    void preservesExistingPasswordAccountWhenMigratingFromV12() {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")) {
            postgres.start();
            DriverManagerDataSource dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);

            Flyway.configure().dataSource(dataSource).target("12").load().migrate();

            Long accountId = jdbc.queryForObject("""
                    INSERT INTO account (email, password_hash) VALUES ('ada@example.com', 'encoded-password')
                    RETURNING id
                    """, Long.class);

            Flyway.configure().dataSource(dataSource).target("14").load().migrate();
            Long githubId = jdbc.queryForObject("""
                    INSERT INTO account (email) VALUES ('github@example.com') RETURNING id
                    """, Long.class);
            jdbc.update("INSERT INTO account_identity (provider, subject, account_id) VALUES ('GITHUB', '123', ?)", githubId);

            Flyway.configure().dataSource(dataSource).load().migrate();

            assertThat(jdbc.queryForMap("SELECT email, password_hash, name FROM account WHERE id = ?", accountId))
                    .containsEntry("name", "user-" + accountId)
                    .containsEntry("email", "ada@example.com")
                    .containsEntry("password_hash", "encoded-password");
            assertThat(jdbc.queryForObject("SELECT name FROM account WHERE id = ?", String.class, githubId))
                    .isEqualTo("user-" + githubId);
            assertThat(jdbc.queryForObject("SELECT account_id FROM account_identity WHERE subject = '123'", Long.class))
                    .isEqualTo(githubId);
        }
    }
}
