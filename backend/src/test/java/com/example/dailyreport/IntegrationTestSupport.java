package com.example.dailyreport;

import com.example.dailyreport.security.SessionActivityFilter;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class IntegrationTestSupport {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    final String password = "generated-" + UUID.randomUUID();

    @BeforeEach
    void resetDatabaseAndSeedUsers() {
        jdbc.update("DELETE FROM daily_report_work_items");
        jdbc.update("DELETE FROM daily_reports");
        jdbc.update("DELETE FROM manager_group_permissions");
        jdbc.update("DELETE FROM users");

        String hash = passwordEncoder.encode(password);
        insertUser(
                "EMPLOYEE-1",
                "E001",
                "employee.one",
                "社員 一",
                "EMPLOYEE",
                "GROUP-1",
                "第一開発グループ",
                hash
        );
        insertUser(
                "EMPLOYEE-2",
                "E002",
                "employee.two",
                "社員 二",
                "EMPLOYEE",
                "GROUP-2",
                "第二開発グループ",
                hash
        );
        insertUser(
                "MANAGER-1",
                "M001",
                "manager.one",
                "上長 一",
                "MANAGER",
                null,
                null,
                hash
        );
        insertUser(
                "ADMIN-1",
                "A001",
                "admin.one",
                "管理者 一",
                "ADMIN",
                null,
                null,
                hash
        );
        jdbc.update(
                "INSERT INTO manager_group_permissions (manager_user_id, group_id) VALUES (?, ?)",
                "MANAGER-1",
                "GROUP-1"
        );
    }

    MockHttpSession login(String loginId) throws Exception {
        MockHttpSession session = new MockHttpSession();
        String csrfToken = csrf(session);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrfToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "loginId": "%s",
                                  "password": "%s"
                                }
                                """.formatted(loginId, password)))
                .andReturn();
        if (result.getResponse().getStatus() != 200) {
            throw new AssertionError(
                    "Login failed with " + result.getResponse().getStatus()
                            + ": " + result.getResponse().getContentAsString()
            );
        }
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    String csrf(MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        if (result.getResponse().getStatus() != 200) {
            throw new AssertionError("Could not obtain CSRF token");
        }
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    void expire(MockHttpSession session) {
        session.setAttribute(
                SessionActivityFilter.LAST_SUCCESSFUL_BUSINESS_API,
                Instant.now().minusSeconds(31 * 60)
        );
    }

    void insertReport(
            String reportId,
            String employeeUserId,
            String employeeId,
            String employeeName,
            String groupId,
            String groupName,
            String reportDate,
            String status
    ) {
        jdbc.update(
                """
                INSERT INTO daily_reports (
                    report_id, employee_user_id, employee_id, employee_name,
                    group_id, group_name, report_date, holiday_type,
                    approval_status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 'PAID_LEAVE', ?)
                """,
                reportId,
                employeeUserId,
                employeeId,
                employeeName,
                groupId,
                groupName,
                java.sql.Date.valueOf(reportDate),
                status
        );
    }

    private void insertUser(
            String userId,
            String employeeId,
            String loginId,
            String name,
            String role,
            String groupId,
            String groupName,
            String hash
    ) {
        boolean employee = "EMPLOYEE".equals(role);
        jdbc.update(
                """
                INSERT INTO users (
                    user_id, employee_id, login_id, password_hash, user_name,
                    user_role, group_id, group_name, break_type_id, break_type_name,
                    work_time_type_id, work_time_type_name, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                userId,
                employeeId,
                loginId,
                hash,
                name,
                role,
                groupId,
                groupName,
                employee ? "BREAK-001" : null,
                employee ? "標準休憩" : null,
                employee ? "WORKTIME-001" : null,
                employee ? "標準勤務" : null,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );
    }
}
