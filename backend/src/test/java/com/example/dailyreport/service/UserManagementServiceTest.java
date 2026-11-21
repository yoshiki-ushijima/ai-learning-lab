package com.example.dailyreport.service;

import com.example.dailyreport.api.ApiDtos.CreateUserRequest;
import com.example.dailyreport.api.ApiDtos.ManagedUserResponse;
import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.exception.ApiException;
import com.example.dailyreport.repository.ManagerGroupPermissionRepository;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserManagementServiceTest {

    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private MasterRepository masterRepository;
    @Mock
    private ManagerGroupPermissionRepository managerGroupPermissionRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private UserManagementService service;

    @BeforeEach
    void setUp() {
        service = new UserManagementService(
                currentUserService,
                userRepository,
                masterRepository,
                managerGroupPermissionRepository,
                passwordEncoder,
                new PasswordPolicy()
        );
        when(currentUserService.requireRole(UserRole.ADMIN)).thenReturn(admin());
    }

    @Test
    void rejectsControlCharactersAndUnknownRoles() {
        CreateUserRequest request = request(
                "EMPLOYEE",
                "利用者\n改行",
                "UNKNOWN",
                "GROUP-1",
                "グループ\t改行",
                "BREAK-001",
                "WORKTIME-001",
                List.of()
        );

        assertThatThrownBy(() -> service.createUser(request))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status().value()).isEqualTo(400);
                    assertThat(exception.fieldErrors())
                            .containsKeys("userName", "groupName", "role");
                });
    }

    @Test
    void requiresEmployeeMasterAssignmentsWhenValuesAreBlank() {
        CreateUserRequest request = request(
                "EMPLOYEE",
                "社員",
                "EMPLOYEE",
                " ",
                " ",
                null,
                null,
                List.of()
        );

        assertThatThrownBy(() -> service.createUser(request))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.fieldErrors()).containsKeys(
                                "groupId",
                                "groupName",
                                "breakTypeId",
                                "workTimeTypeId"
                        )
                );
    }

    @Test
    void rejectsUnknownManagerGroupsAndAcceptsNoPermissionList() {
        CreateUserRequest unknown = request(
                "MANAGER",
                "上長",
                "MANAGER",
                null,
                null,
                null,
                null,
                List.of("UNKNOWN")
        );
        assertThatThrownBy(() -> service.createUser(unknown))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.fieldErrors())
                                .containsKey("managerGroupIds")
                );

        CreateUserRequest noPermissions = request(
                "MANAGER",
                "上長",
                "MANAGER",
                null,
                null,
                null,
                null,
                null
        );
        when(passwordEncoder.encode("Initial-Password-123!")).thenReturn("encoded");

        ManagedUserResponse response = service.createUser(noPermissions);

        assertThat(response.role()).isEqualTo("MANAGER");
        assertThat(response.managerGroupIds()).isEmpty();
        verify(userRepository).insert(any(AppUser.class));
        verify(managerGroupPermissionRepository).insertAll(
                response.userId(),
                List.of()
        );
    }

    @Test
    void allowsManagerPermissionsForHistoricalGroupsAndNormalizesDuplicates() {
        when(masterRepository.findHistoricalGroupCandidates(List.of()))
                .thenReturn(List.of(new MasterRepository.HistoricalGroupCandidate(
                        "LEGACY-1",
                        "旧グループ",
                        LocalDate.of(2026, 1, 1),
                        "REPORT-OLD"
                )));
        when(passwordEncoder.encode("Initial-Password-123!")).thenReturn("encoded");
        CreateUserRequest request = request(
                "MANAGER",
                "上長",
                "MANAGER",
                null,
                null,
                null,
                null,
                List.of("LEGACY-1", "LEGACY-1")
        );

        ManagedUserResponse response = service.createUser(request);

        assertThat(response.managerGroupIds()).containsExactly("LEGACY-1");
        verify(managerGroupPermissionRepository).insertAll(
                response.userId(),
                List.of("LEGACY-1")
        );
    }

    private CreateUserRequest request(
            String employeeId,
            String userName,
            String role,
            String groupId,
            String groupName,
            String breakTypeId,
            String workTimeTypeId,
            List<String> managerGroupIds
    ) {
        return new CreateUserRequest(
                employeeId,
                employeeId.toLowerCase(java.util.Locale.ROOT) + ".local",
                userName,
                role,
                "Initial-Password-123!",
                groupId,
                groupName,
                breakTypeId,
                workTimeTypeId,
                managerGroupIds
        );
    }

    private AppUser admin() {
        OffsetDateTime now = OffsetDateTime.now();
        return new AppUser(
                "ADMIN-1",
                "A001",
                "admin.local",
                "hash",
                "管理者",
                UserRole.ADMIN,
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
