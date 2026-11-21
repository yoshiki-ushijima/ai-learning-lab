package com.example.dailyreport.config;

import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.service.PasswordPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Map;

@Component
@Profile("local")
public class InitialAdminSeeder implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(InitialAdminSeeder.class);
    private static final String INITIAL_USER_ID = "ADMIN-0001";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final String employeeId;
    private final String loginId;
    private final String name;
    private final String password;

    public InitialAdminSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            @Value("${app.bootstrap-admin.employee-id:}") String employeeId,
            @Value("${app.bootstrap-admin.login-id:}") String loginId,
            @Value("${app.bootstrap-admin.name:}") String name,
            @Value("${app.bootstrap-admin.password:}") String password
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.employeeId = employeeId;
        this.loginId = loginId;
        this.name = normalizeUtf8Property(name);
        this.password = normalizeUtf8Property(password);
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean noSettings = employeeId.isBlank()
                && loginId.isBlank()
                && name.isBlank()
                && password.isEmpty();
        if (noSettings) {
            return;
        }
        if (employeeId.isBlank()
                || loginId.isBlank()
                || name.isBlank()
                || password.isEmpty()) {
            throw new IllegalStateException(
                    "All APP_BOOTSTRAP_ADMIN_* values must be set together"
            );
        }
        validateSettings();

        userRepository.findByLoginId(loginId).ifPresent(user -> {
            if (user.role() != UserRole.ADMIN) {
                throw new IllegalStateException(
                        "APP_BOOTSTRAP_ADMIN_LOGIN_ID belongs to a non-admin user"
                );
            }
        });
        if (userRepository.findByLoginId(loginId).isPresent()) {
            LOG.info("Initial administrator account already exists; bootstrap skipped");
            return;
        }
        if (userRepository.findById(INITIAL_USER_ID).isPresent()) {
            throw new IllegalStateException(
                    "Initial administrator user ID is already in use"
            );
        }
        if (userRepository.existsByEmployeeId(employeeId)) {
            throw new IllegalStateException(
                    "Initial administrator employee ID is already in use"
            );
        }

        OffsetDateTime now = OffsetDateTime.now();
        userRepository.insert(new AppUser(
                INITIAL_USER_ID,
                employeeId,
                loginId,
                passwordEncoder.encode(password),
                name,
                UserRole.ADMIN,
                null,
                null,
                null,
                null,
                null,
                null,
                now,
                now
        ));
        LOG.info("Initial administrator account created");
    }

    private void validateSettings() {
        if (!employeeId.matches("[A-Za-z0-9_.-]+") || employeeId.length() > 20) {
            throw new IllegalStateException(
                    "APP_BOOTSTRAP_ADMIN_EMPLOYEE_ID is invalid"
            );
        }
        if (!loginId.matches("[A-Za-z0-9_.-]+") || loginId.length() > 80) {
            throw new IllegalStateException(
                    "APP_BOOTSTRAP_ADMIN_LOGIN_ID is invalid"
            );
        }
        if (name.length() > 120 || containsForbiddenControl(name)) {
            throw new IllegalStateException(
                    "APP_BOOTSTRAP_ADMIN_NAME is invalid"
            );
        }
        Map<String, String> passwordErrors = passwordPolicy.creationErrors(password);
        if (!passwordErrors.isEmpty()) {
            throw new IllegalStateException(
                    "APP_BOOTSTRAP_ADMIN_PASSWORD does not meet the password policy"
            );
        }
    }

    private boolean containsForbiddenControl(String value) {
        return value.codePoints().anyMatch(codePoint ->
                codePoint <= 0x1f
                        || codePoint >= 0x7f && codePoint <= 0x9f
                        || codePoint == 0x2028
                        || codePoint == 0x2029
        );
    }

    static String normalizeUtf8Property(String value) {
        if (value.codePoints().noneMatch(codePoint ->
                codePoint >= 0x80 && codePoint <= 0x9f
        )) {
            return value;
        }
        String decoded = new String(
                value.getBytes(StandardCharsets.ISO_8859_1),
                StandardCharsets.UTF_8
        );
        return decoded.indexOf('\uFFFD') >= 0 ? value : decoded;
    }
}
