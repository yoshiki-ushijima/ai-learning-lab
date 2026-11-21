package com.example.dailyreport;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReportApiIntegrationTest extends IntegrationTestSupport {

    @Test
    void employeeCanCreateOnlyOwnReportAndCalculationsAreStored() throws Exception {
        MockHttpSession employee = login("employee.one");
        String token = csrf(employee);

        mockMvc.perform(post("/api/reports")
                        .session(employee)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "reportDate":"2026-12-21",
                                  "holidayType":"WORKDAY",
                                  "startTime":"09:00",
                                  "endTime":"18:00",
                                  "remarks":"実装",
                                  "workItems":[
                                    {
                                      "projectId":"PROJECT-001",
                                      "workCategoryId":"CATEGORY-001",
                                      "workMinutes":480
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeUserId").value("EMPLOYEE-1"))
                .andExpect(jsonPath("$.breakMinutes").value(60))
                .andExpect(jsonPath("$.workMinutes").value(480))
                .andExpect(jsonPath("$.regularWorkMinutes").value(480))
                .andExpect(jsonPath("$.overtimeWorkMinutes").value(0))
                .andExpect(jsonPath("$.nightWorkMinutes").value(0))
                .andExpect(jsonPath("$.totalWorkItemMinutes").value(480))
                .andExpect(jsonPath("$.workItems", hasSize(1)));

        MockHttpSession manager = login("manager.one");
        String managerToken = csrf(manager);
        mockMvc.perform(post("/api/reports")
                        .session(manager)
                        .header("X-CSRF-TOKEN", managerToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "reportDate":"2026-12-22",
                                  "holidayType":"PAID_LEAVE",
                                  "remarks":"",
                                  "workItems":[]
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void roleSearchAndDetailUseHistoricalReportGroupAccess() throws Exception {
        insertReport(
                "REPORT-OLD-G1",
                "EMPLOYEE-2",
                "E002",
                "社員 二",
                "GROUP-1",
                "旧第一グループ",
                "2026-11-30",
                "DRAFT"
        );
        insertReport(
                "REPORT-G2",
                "EMPLOYEE-2",
                "E002",
                "社員 二",
                "GROUP-2",
                "第二開発グループ",
                "2026-12-01",
                "DRAFT"
        );

        MockHttpSession employee = login("employee.one");
        mockMvc.perform(get("/api/reports")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31")
                        .session(employee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/reports/REPORT-OLD-G1").session(employee))
                .andExpect(status().isForbidden());

        MockHttpSession manager = login("manager.one");
        mockMvc.perform(get("/api/reports")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31")
                        .session(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reportId").value("REPORT-OLD-G1"))
                .andExpect(jsonPath("$[0].groupId").value("GROUP-1"));
        mockMvc.perform(get("/api/reports/REPORT-OLD-G1").session(manager))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/reports")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31")
                        .param("employeeId", "E002")
                        .session(manager))
                .andExpect(status().isForbidden());

        MockHttpSession admin = login("admin.one");
        mockMvc.perform(get("/api/reports")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31")
                        .session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void validationErrorsAndDuplicateDateDoNotWriteData() throws Exception {
        MockHttpSession employee = login("employee.one");
        String invalidToken = csrf(employee);
        mockMvc.perform(post("/api/reports")
                        .session(employee)
                        .header("X-CSRF-TOKEN", invalidToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "reportDate":"2026-02-30",
                                  "holidayType":"WORKDAY",
                                  "startTime":"09:00",
                                  "endTime":"18:00",
                                  "workItems":[]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        String token = csrf(employee);
        String validBody = """
                {
                  "reportDate":"2026-12-20",
                  "holidayType":"PAID_LEAVE",
                  "remarks":"",
                  "workItems":[]
                }
                """;
        mockMvc.perform(post("/api/reports")
                        .session(employee)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content(validBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.breakMinutes").doesNotExist())
                .andExpect(jsonPath("$.workMinutes").doesNotExist())
                .andExpect(jsonPath("$.approvalStatus").value("DRAFT"));

        String duplicateToken = csrf(employee);
        mockMvc.perform(post("/api/reports")
                        .session(employee)
                        .header("X-CSRF-TOKEN", duplicateToken)
                        .contentType("application/json")
                        .content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_REPORT_DATE"));
    }

    @Test
    void pendingReportCannotBeUpdated() throws Exception {
        insertReport(
                "REPORT-PENDING",
                "EMPLOYEE-1",
                "E001",
                "社員 一",
                "GROUP-1",
                "第一開発グループ",
                "2026-12-18",
                "PENDING"
        );
        MockHttpSession employee = login("employee.one");
        String token = csrf(employee);
        mockMvc.perform(put("/api/reports/REPORT-PENDING")
                        .session(employee)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "reportDate":"2026-12-18",
                                  "holidayType":"PAID_LEAVE",
                                  "remarks":"変更",
                                  "workItems":[]
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REPORT_NOT_EDITABLE"));
    }

    @Test
    void adminSearchUsesDateThenEmployeeOrder() throws Exception {
        insertReport(
                "SORT-EMPLOYEE-2",
                "EMPLOYEE-2",
                "E002",
                "社員 二",
                "GROUP-2",
                "第二開発グループ",
                "2026-12-10",
                "DRAFT"
        );
        insertReport(
                "SORT-EMPLOYEE-1",
                "EMPLOYEE-1",
                "E001",
                "社員 一",
                "GROUP-1",
                "第一開発グループ",
                "2026-12-10",
                "DRAFT"
        );
        insertReport(
                "SORT-OLDER",
                "EMPLOYEE-1",
                "E001",
                "社員 一",
                "GROUP-1",
                "第一開発グループ",
                "2026-12-09",
                "DRAFT"
        );

        MockHttpSession admin = login("admin.one");
        mockMvc.perform(get("/api/reports?month=2026-12").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportId").value("SORT-EMPLOYEE-1"))
                .andExpect(jsonPath("$[0].employeeId").value("E001"))
                .andExpect(jsonPath("$[1].reportId").value("SORT-EMPLOYEE-2"))
                .andExpect(jsonPath("$[1].employeeId").value("E002"))
                .andExpect(jsonPath("$[2].reportId").value("SORT-OLDER"));
    }
}
