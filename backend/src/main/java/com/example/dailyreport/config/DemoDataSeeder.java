package com.example.dailyreport.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;

@Component
@Profile({"local", "test"})
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transaction;
    private final String demoPassword;

    public DemoDataSeeder(
            NamedParameterJdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            PlatformTransactionManager transactionManager,
            @Value("${app.demo.password:}") String demoPassword
    ) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.transaction = new TransactionTemplate(transactionManager);
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (demoPassword == null || demoPassword.isEmpty()) {
            LOG.info("Demo account seeding skipped because APP_DEMO_PASSWORD is not set");
            return;
        }
        if (demoPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("APP_DEMO_PASSWORD exceeds the BCrypt byte limit");
        }
        transaction.executeWithoutResult(status -> seedUsers(passwordEncoder.encode(demoPassword)));
        LOG.info("Local/test demo accounts ensured");
    }

    private void seedUsers(String passwordHash) {
        insertUser(
                "DEMO-EMPLOYEE",
                "DEMO-EMPLOYEE",
                "demo.employee",
                "デモ社員",
                "EMPLOYEE",
                "DEMO-GROUP",
                "デモグループ",
                "BREAK-001",
                "標準休憩",
                "WORKTIME-001",
                "標準勤務",
                passwordHash
        );
        insertUser(
                "DEMO-MANAGER",
                "DEMO-MANAGER",
                "demo.manager",
                "デモ上長",
                "MANAGER",
                null,
                null,
                null,
                null,
                null,
                null,
                passwordHash
        );
        insertUser(
                "DEMO-ADMIN",
                "DEMO-ADMIN",
                "demo.admin",
                "デモ管理者",
                "ADMIN",
                null,
                null,
                null,
                null,
                null,
                null,
                passwordHash
        );
        jdbc.update(
                """
                INSERT INTO manager_group_permissions (manager_user_id, group_id)
                SELECT :managerUserId, :groupId
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM manager_group_permissions
                    WHERE manager_user_id = :managerUserId
                      AND group_id = :groupId
                )
                """,
                new MapSqlParameterSource()
                        .addValue("managerUserId", "DEMO-MANAGER")
                        .addValue("groupId", "DEMO-GROUP")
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
            String breakTypeId,
            String breakTypeName,
            String workTimeTypeId,
            String workTimeTypeName,
            String passwordHash
    ) {
        jdbc.update(
                """
                INSERT INTO users (
                    user_id, employee_id, login_id, password_hash, user_name,
                    user_role, group_id, group_name, break_type_id, break_type_name,
                    work_time_type_id, work_time_type_name
                )
                SELECT
                    :userId, :employeeId, :loginId, :passwordHash, :name,
                    :role, :groupId, :groupName, :breakTypeId, :breakTypeName,
                    :workTimeTypeId, :workTimeTypeName
                WHERE NOT EXISTS (
                    SELECT 1 FROM users WHERE user_id = :userId
                )
                """,
                new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("employeeId", employeeId)
                        .addValue("loginId", loginId)
                        .addValue("passwordHash", passwordHash)
                        .addValue("name", name)
                        .addValue("role", role)
                        .addValue("groupId", groupId)
                        .addValue("groupName", groupName)
                        .addValue("breakTypeId", breakTypeId)
                        .addValue("breakTypeName", breakTypeName)
                        .addValue("workTimeTypeId", workTimeTypeId)
                        .addValue("workTimeTypeName", workTimeTypeName)
        );
    }
}
