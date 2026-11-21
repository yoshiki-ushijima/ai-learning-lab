package com.example.dailyreport;

import com.example.dailyreport.config.DemoDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemoDataSeederIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private NamedParameterJdbcTemplate namedJdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void seedsDemoAccountsAndPermissionsOnlyOnce() {
        DemoDataSeeder seeder = new DemoDataSeeder(
                namedJdbc,
                passwordEncoder,
                transactionManager,
                "Demo-Initial-123!"
        );

        seeder.run(null);
        seeder.run(null);

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE user_id LIKE 'DEMO-%'",
                Integer.class
        )).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM manager_group_permissions
                WHERE manager_user_id = 'DEMO-MANAGER'
                  AND group_id = 'DEMO-GROUP'
                """,
                Integer.class
        )).isEqualTo(1);
        String hash = jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE user_id = 'DEMO-EMPLOYEE'",
                String.class
        );
        assertThat(passwordEncoder.matches("Demo-Initial-123!", hash)).isTrue();
    }

    @Test
    void skipsEmptyPasswordsAndRejectsPasswordsOverTheBcryptByteLimit() {
        new DemoDataSeeder(
                namedJdbc,
                passwordEncoder,
                transactionManager,
                ""
        ).run(null);
        new DemoDataSeeder(
                namedJdbc,
                passwordEncoder,
                transactionManager,
                null
        ).run(null);

        DemoDataSeeder oversized = new DemoDataSeeder(
                namedJdbc,
                passwordEncoder,
                transactionManager,
                "あ".repeat(25)
        );
        assertThatThrownBy(() -> oversized.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BCrypt byte limit");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE user_id LIKE 'DEMO-%'",
                Integer.class
        )).isZero();
    }
}
