package com.example.dailyreport.repository;

import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private static final String USER_COLUMNS = """
            user_id, employee_id, login_id, password_hash, user_name, user_role,
            group_id, group_name, break_type_id, break_type_name,
            work_time_type_id, work_time_type_name, created_at, updated_at
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public UserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AppUser> findByLoginId(String loginId) {
        List<AppUser> users = jdbc.query(
                "SELECT " + USER_COLUMNS + " FROM users WHERE login_id = :loginId",
                new MapSqlParameterSource("loginId", loginId),
                this::mapUser
        );
        return users.stream().findFirst();
    }

    public Optional<AppUser> findById(String userId) {
        List<AppUser> users = jdbc.query(
                "SELECT " + USER_COLUMNS + " FROM users WHERE user_id = :userId",
                new MapSqlParameterSource("userId", userId),
                this::mapUser
        );
        return users.stream().findFirst();
    }

    public List<AppUser> findAll() {
        return jdbc.query(
                """
                SELECT %s
                FROM users
                ORDER BY
                    CASE user_role
                        WHEN 'ADMIN' THEN 0
                        WHEN 'MANAGER' THEN 1
                        ELSE 2
                    END,
                    employee_id,
                    user_id
                """.formatted(USER_COLUMNS),
                this::mapUser
        );
    }

    public boolean existsByEmployeeId(String employeeId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users WHERE employee_id = :employeeId)",
                new MapSqlParameterSource("employeeId", employeeId),
                Boolean.class
        ));
    }

    public boolean existsByLoginId(String loginId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users WHERE login_id = :loginId)",
                new MapSqlParameterSource("loginId", loginId),
                Boolean.class
        ));
    }

    public void insert(AppUser user) {
        jdbc.update(
                """
                INSERT INTO users (
                    user_id, employee_id, login_id, password_hash, user_name,
                    user_role, group_id, group_name, break_type_id, break_type_name,
                    work_time_type_id, work_time_type_name, created_at, updated_at
                ) VALUES (
                    :userId, :employeeId, :loginId, :passwordHash, :userName,
                    :userRole, :groupId, :groupName, :breakTypeId, :breakTypeName,
                    :workTimeTypeId, :workTimeTypeName, :createdAt, :updatedAt
                )
                """,
                new MapSqlParameterSource()
                        .addValue("userId", user.userId())
                        .addValue("employeeId", user.employeeId())
                        .addValue("loginId", user.loginId())
                        .addValue("passwordHash", user.passwordHash())
                        .addValue("userName", user.employeeName())
                        .addValue("userRole", user.role().name())
                        .addValue("groupId", user.groupId())
                        .addValue("groupName", user.groupName())
                        .addValue("breakTypeId", user.breakTypeId())
                        .addValue("breakTypeName", user.breakTypeName())
                        .addValue("workTimeTypeId", user.workTimeTypeId())
                        .addValue("workTimeTypeName", user.workTimeTypeName())
                        .addValue("createdAt", user.createdAt())
                        .addValue("updatedAt", user.updatedAt())
        );
    }

    public Optional<AppUser> findEmployeeByEmployeeId(String employeeId) {
        List<AppUser> users = jdbc.query(
                """
                SELECT %s
                FROM users
                WHERE employee_id = :employeeId AND user_role = 'EMPLOYEE'
                """.formatted(USER_COLUMNS),
                new MapSqlParameterSource("employeeId", employeeId),
                this::mapUser
        );
        return users.stream().findFirst();
    }

    public List<AppUser> findAllEmployees() {
        return jdbc.query(
                "SELECT " + USER_COLUMNS
                        + " FROM users WHERE user_role = 'EMPLOYEE' ORDER BY employee_id, user_id",
                this::mapUser
        );
    }

    public List<AppUser> findEmployeesInGroups(List<String> groupIds) {
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query(
                """
                SELECT %s
                FROM users
                WHERE user_role = 'EMPLOYEE' AND group_id IN (:groupIds)
                ORDER BY employee_id, user_id
                """.formatted(USER_COLUMNS),
                new MapSqlParameterSource("groupIds", groupIds),
                this::mapUser
        );
    }

    public List<String> findEmployeeGroupIds() {
        return jdbc.query(
                """
                SELECT DISTINCT group_id
                FROM users
                WHERE user_role = 'EMPLOYEE' AND group_id IS NOT NULL
                """,
                (resultSet, rowNumber) -> resultSet.getString(1)
        );
    }

    private AppUser mapUser(ResultSet resultSet, int rowNumber) throws SQLException {
        return new AppUser(
                resultSet.getString("user_id"),
                resultSet.getString("employee_id"),
                resultSet.getString("login_id"),
                resultSet.getString("password_hash"),
                resultSet.getString("user_name"),
                UserRole.fromDatabase(resultSet.getString("user_role")),
                resultSet.getString("group_id"),
                resultSet.getString("group_name"),
                resultSet.getString("break_type_id"),
                resultSet.getString("break_type_name"),
                resultSet.getString("work_time_type_id"),
                resultSet.getString("work_time_type_name"),
                resultSet.getObject("created_at", OffsetDateTime.class),
                resultSet.getObject("updated_at", OffsetDateTime.class)
        );
    }
}
