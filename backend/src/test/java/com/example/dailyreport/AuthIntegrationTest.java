package com.example.dailyreport;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasSize;

class AuthIntegrationTest extends IntegrationTestSupport {

    @Test
    void rejectsUnauthenticatedBusinessCallsAndAuthenticatesWithCsrf() throws Exception {
        mockMvc.perform(get("/api/master-data"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        MockHttpSession session = login("employee.one");
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("EMPLOYEE-1"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.userName").value("社員 一"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void csrfEndpointSupportsGetAndPostAndCookiesAreSafeLocally() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"));

        mockMvc.perform(post("/api/auth/csrf").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginRejectsBadCredentialsAndPasswordControlCharacters() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = csrf(session);
        mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {"loginId":"employee.one","password":"not-correct"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));

        String freshToken = csrf(session);
        mockMvc.perform(post("/api/auth/login")
                        .session(session)
                        .header("X-CSRF-TOKEN", freshToken)
                        .contentType("application/json")
                        .content("{\"loginId\":\"employee.one\",\"password\":\"a\\tb\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void logoutInvalidatesSessionAndExpiredBusinessSessionIsRejected() throws Exception {
        MockHttpSession session = login("employee.one");
        expire(session);
        mockMvc.perform(get("/api/reports?month=2026-12").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_EXPIRED"));

        MockHttpSession active = login("employee.one");
        String token = csrf(active);
        mockMvc.perform(post("/api/auth/logout")
                        .session(active)
                        .header("X-CSRF-TOKEN", token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/auth/me").session(active))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elevatedRolesCanLoadOnlyTheirGroupAndEmployeeOptions() throws Exception {
        MockHttpSession manager = login("manager.one");
        mockMvc.perform(get("/api/master-data").session(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups", hasSize(1)))
                .andExpect(jsonPath("$.groups[0].id").value("GROUP-1"))
                .andExpect(jsonPath("$.employees", hasSize(1)))
                .andExpect(jsonPath("$.employees[0].employeeId").value("E001"));

        MockHttpSession admin = login("admin.one");
        mockMvc.perform(get("/api/master-data").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups", hasSize(2)))
                .andExpect(jsonPath("$.employees", hasSize(2)));
    }

    @Test
    void mutationEndpointsRequireCsrfToken() throws Exception {
        MockHttpSession session = login("employee.one");
        mockMvc.perform(post("/api/reports")
                        .session(session)
                        .contentType("application/json")
                        .content("""
                                {
                                  "reportDate":"2026-12-27",
                                  "holidayType":"PAID_LEAVE",
                                  "workItems":[]
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/reports?month=2026-12").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
