package com.example.dailyreport;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(
        named = "RUN_POSTGRES_INTEGRATION_TESTS",
        matches = "(?i)true"
)
class PostgreSQLConnectionIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void connectsToTheCreatedPostgresDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL())
                    .startsWith("jdbc:postgresql:")
                    .contains("daily_report");
        }

        assertThat(jdbc.queryForObject(
                "SELECT current_database()",
                String.class
        )).isEqualTo("daily_report");
        assertThat(jdbc.queryForObject(
                "SELECT current_user",
                String.class
        )).isEqualTo("daily_report_app");
        assertThat(jdbc.queryForObject(
                "SELECT current_setting('server_version')",
                String.class
        )).startsWith("17.");
    }

    @Test
    void schemaAndMasterDataMatchTheBasicDesign() {
        List<String> tables = jdbc.queryForList(
                """
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                ORDER BY table_name
                """,
                String.class
        );
        assertThat(tables).containsExactlyInAnyOrder(
                "break_type_periods",
                "break_types",
                "daily_report_work_items",
                "daily_reports",
                "holiday_types",
                "manager_group_permissions",
                "projects",
                "users",
                "work_categories",
                "work_time_types"
        );
        assertThat(jdbc.queryForObject(
                """
                SELECT count(*)
                FROM information_schema.table_constraints
                WHERE constraint_schema = current_schema()
                """,
                Integer.class
        )).isEqualTo(92);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM holiday_types",
                Integer.class
        )).isEqualTo(5);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM projects",
                Integer.class
        )).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM work_categories",
                Integer.class
        )).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM break_types",
                Integer.class
        )).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM break_type_periods",
                Integer.class
        )).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM work_time_types",
                Integer.class
        )).isEqualTo(1);
    }

    @Test
    void authenticationLookupUsesThePostgresBackend() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String token = JsonPath.read(
                csrfResult.getResponse().getContentAsString(),
                "$.token"
        );

        mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "loginId": "postgres.connection.probe",
                                  "password": "not-a-real-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }
}
