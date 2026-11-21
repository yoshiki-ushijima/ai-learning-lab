package com.example.dailyreport.config;

import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.service.PasswordPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InitialAdminSeederTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private PasswordPolicy passwordPolicy;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        passwordPolicy = new PasswordPolicy();
    }

    @Test
    void decodesUtf8PropertiesThatWereReadAsLatin1() {
        String original = "システム管理者 パスワード-123";
        String mojibake = new String(
                original.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.ISO_8859_1
        );

        assertThat(InitialAdminSeeder.normalizeUtf8Property(mojibake))
                .isEqualTo(original);
    }

    @Test
    void keepsAsciiEnvironmentValuesAndAlreadyDecodedUnicode() {
        assertThat(InitialAdminSeeder.normalizeUtf8Property(
                "Admin-Initial-123"
        )).isEqualTo("Admin-Initial-123");
        assertThat(InitialAdminSeeder.normalizeUtf8Property(
                "システム管理者"
        )).isEqualTo("システム管理者");
        assertThat(InitialAdminSeeder.normalizeUtf8Property(
                "\u0080"
        )).isEqualTo("\u0080");
    }

    @Test
    void skipsBootstrapWhenNoSettingsAreProvided() {
        InitialAdminSeeder seeder = seeder("", "", "", "");

        seeder.run(null);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void requiresAllBootstrapSettingsTogether() {
        InitialAdminSeeder seeder = seeder("A001", "", "管理者", "Admin-Initial-123!");

        assertThatThrownBy(() -> seeder.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("All APP_BOOTSTRAP_ADMIN_* values");
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void rejectsInvalidEmployeeIdLoginIdNameAndPasswordSettings() {
        assertThatThrownBy(() -> seeder(
                "invalid/id",
                "admin.local",
                "管理者",
                "Admin-Initial-123!"
        ).run(null)).hasMessageContaining("EMPLOYEE_ID");
        assertThatThrownBy(() -> seeder(
                "A001",
                "invalid login",
                "管理者",
                "Admin-Initial-123!"
        ).run(null)).hasMessageContaining("LOGIN_ID");
        assertThatThrownBy(() -> seeder(
                "A001",
                "admin.local",
                "管理者\n改行",
                "Admin-Initial-123!"
        ).run(null)).hasMessageContaining("NAME");
        assertThatThrownBy(() -> seeder(
                "A001",
                "admin.local",
                "管理者",
                "too-short"
        ).run(null)).hasMessageContaining("PASSWORD");
    }

    @Test
    void skipsWhenTheLoginIdAlreadyBelongsToAnAdministrator() {
        when(userRepository.findByLoginId("admin.local"))
                .thenReturn(Optional.of(user(UserRole.ADMIN)));

        seeder().run(null);

        verify(userRepository, never()).insert(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsAnExistingLoginIdOwnedByAnotherRole() {
        when(userRepository.findByLoginId("admin.local"))
                .thenReturn(Optional.of(user(UserRole.MANAGER)));

        assertThatThrownBy(() -> seeder().run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non-admin user");
    }

    @Test
    void rejectsReservedUserIdAndDuplicateEmployeeId() {
        when(userRepository.findByLoginId("admin.local")).thenReturn(Optional.empty());
        when(userRepository.findById("ADMIN-0001"))
                .thenReturn(Optional.of(user(UserRole.ADMIN)));
        assertThatThrownBy(() -> seeder().run(null))
                .hasMessageContaining("user ID is already in use");

        when(userRepository.findById("ADMIN-0001")).thenReturn(Optional.empty());
        when(userRepository.existsByEmployeeId("A001")).thenReturn(true);
        assertThatThrownBy(() -> seeder().run(null))
                .hasMessageContaining("employee ID is already in use");
    }

    @Test
    void createsTheConfiguredAdministratorWithAHashedPassword() {
        when(userRepository.findByLoginId("admin.local")).thenReturn(Optional.empty());
        when(userRepository.findById("ADMIN-0001")).thenReturn(Optional.empty());
        when(userRepository.existsByEmployeeId("A001")).thenReturn(false);
        when(passwordEncoder.encode("Admin-Initial-123!")).thenReturn("encoded-secret");

        seeder().run(null);

        ArgumentCaptor<AppUser> captured = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).insert(captured.capture());
        AppUser inserted = captured.getValue();
        assertThat(inserted.userId()).isEqualTo("ADMIN-0001");
        assertThat(inserted.employeeId()).isEqualTo("A001");
        assertThat(inserted.loginId()).isEqualTo("admin.local");
        assertThat(inserted.passwordHash()).isEqualTo("encoded-secret");
        assertThat(inserted.role()).isEqualTo(UserRole.ADMIN);
        assertThat(inserted.createdAt()).isEqualTo(inserted.updatedAt());
    }

    private InitialAdminSeeder seeder() {
        return seeder(
                "A001",
                "admin.local",
                "システム管理者",
                "Admin-Initial-123!"
        );
    }

    private InitialAdminSeeder seeder(
            String employeeId,
            String loginId,
            String name,
            String password
    ) {
        return new InitialAdminSeeder(
                userRepository,
                passwordEncoder,
                passwordPolicy,
                employeeId,
                loginId,
                name,
                password
        );
    }

    private AppUser user(UserRole role) {
        OffsetDateTime now = OffsetDateTime.now();
        return new AppUser(
                "EXISTING-USER",
                "A900",
                "admin.local",
                "hash",
                "既存管理者",
                role,
                null,
                null,
                null,
                null,
                null,
                null,
                now,
                now
        );
    }
}
