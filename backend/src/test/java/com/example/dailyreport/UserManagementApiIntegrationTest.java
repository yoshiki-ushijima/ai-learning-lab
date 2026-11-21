package com.example.dailyreport;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserManagementApiIntegrationTest extends IntegrationTestSupport {

    @Test
    void onlyAdminCanReadUserManagementList() throws Exception {
        MockHttpSession employee = login("employee.one");
        mockMvc.perform(get("/api/admin/users").session(employee))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        MockHttpSession manager = login("manager.one");
        mockMvc.perform(get("/api/admin/users").session(manager))
                .andExpect(status().isForbidden());

        MockHttpSession admin = login("admin.one");
        mockMvc.perform(get("/api/admin/users").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].loginId").exists())
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void adminCanCreateEmployeeWithHashedInitialPassword() throws Exception {
        MockHttpSession admin = login("admin.one");
        String token = csrf(admin);
        String initialPassword = "Initial-User-123!";

        mockMvc.perform(post("/api/admin/users")
                        .session(admin)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "employeeId":"E003",
                                  "loginId":"employee.three",
                                  "userName":"社員 三",
                                  "role":"EMPLOYEE",
                                  "password":"Initial-User-123!",
                                  "groupId":"GROUP-3",
                                  "groupName":"第三開発グループ",
                                  "breakTypeId":"BREAK-001",
                                  "workTimeTypeId":"WORKTIME-001",
                                  "managerGroupIds":[]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").isNotEmpty())
                .andExpect(jsonPath("$.employeeId").value("E003"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.breakTypeName").value("標準休憩"))
                .andExpect(jsonPath("$.workTimeTypeName").value("標準勤務"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String storedHash = jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE login_id = ?",
                String.class,
                "employee.three"
        );
        assertThat(storedHash).doesNotContain(initialPassword);
        assertThat(passwordEncoder.matches(initialPassword, storedHash)).isTrue();

        MockHttpSession createdEmployee = new MockHttpSession();
        String createdToken = csrf(createdEmployee);
        mockMvc.perform(post("/api/auth/login")
                        .session(createdEmployee)
                        .header("X-CSRF-TOKEN", createdToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "loginId":"employee.three",
                                  "password":"Initial-User-123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value("E003"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"));
    }

    @Test
    void adminCanCreateManagerWithGroupPermissions() throws Exception {
        MockHttpSession admin = login("admin.one");
        String token = csrf(admin);

        mockMvc.perform(post("/api/admin/users")
                        .session(admin)
                        .header("X-CSRF-TOKEN", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "employeeId":"M002",
                                  "loginId":"manager.two",
                                  "userName":"上長 二",
                                  "role":"MANAGER",
                                  "password":"Manager-Initial-123",
                                  "groupId":null,
                                  "groupName":null,
                                  "breakTypeId":null,
                                  "workTimeTypeId":null,
                                  "managerGroupIds":["GROUP-2","GROUP-1","GROUP-2"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.managerGroupIds", hasSize(2)))
                .andExpect(jsonPath("$.managerGroupIds[0]").value("GROUP-1"))
                .andExpect(jsonPath("$.managerGroupIds[1]").value("GROUP-2"));

        assertThat(jdbc.queryForList(
                """
                SELECT group_id
                FROM manager_group_permissions
                WHERE manager_user_id = (
                    SELECT user_id FROM users WHERE login_id = 'manager.two'
                )
                ORDER BY group_id
                """,
                String.class
        )).containsExactly("GROUP-1", "GROUP-2");
    }

    @Test
    void invalidAndDuplicateUserRequestsAreRejectedWithoutWrites() throws Exception {
        MockHttpSession admin = login("admin.one");
        String invalidToken = csrf(admin);
        mockMvc.perform(post("/api/admin/users")
                        .session(admin)
                        .header("X-CSRF-TOKEN", invalidToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "employeeId":"E900",
                                  "loginId":"employee.nine",
                                  "userName":"社員 九",
                                  "role":"EMPLOYEE",
                                  "password":"short",
                                  "groupId":"",
                                  "groupName":"",
                                  "breakTypeId":"BREAK-UNKNOWN",
                                  "workTimeTypeId":"WORKTIME-UNKNOWN",
                                  "managerGroupIds":[]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.groupId").exists())
                .andExpect(jsonPath("$.fieldErrors.breakTypeId").exists());

        String mismatchToken = csrf(admin);
        mockMvc.perform(post("/api/admin/users")
                        .session(admin)
                        .header("X-CSRF-TOKEN", mismatchToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "employeeId":"E901",
                                  "loginId":"employee.nine-one",
                                  "userName":"社員 九一",
                                  "role":"EMPLOYEE",
                                  "password":"Known-Group-123!",
                                  "groupId":"GROUP-1",
                                  "groupName":"第一開発グループ第一開発グループ",
                                  "breakTypeId":"BREAK-001",
                                  "workTimeTypeId":"WORKTIME-001",
                                  "managerGroupIds":[]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.groupName")
                        .value("登録済みグループIDの名称は「第一開発グループ」です。"));

        String duplicateToken = csrf(admin);
        mockMvc.perform(post("/api/admin/users")
                        .session(admin)
                        .header("X-CSRF-TOKEN", duplicateToken)
                        .contentType("application/json")
                        .content("""
                                {
                                  "employeeId":"E001",
                                  "loginId":"employee.one",
                                  "userName":"重複社員",
                                  "role":"ADMIN",
                                  "password":"Duplicate-User-123!",
                                  "groupId":null,
                                  "groupName":null,
                                  "breakTypeId":null,
                                  "workTimeTypeId":null,
                                  "managerGroupIds":[]
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_CONFLICT"))
                .andExpect(jsonPath("$.fieldErrors.employeeId").exists())
                .andExpect(jsonPath("$.fieldErrors.loginId").exists());

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM users",
                Integer.class
        )).isEqualTo(4);
    }
}
