package com.example.dailyreport.service;

import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.repository.ManagerGroupPermissionRepository;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MasterDataServiceTest {

    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private MasterRepository masterRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ManagerGroupPermissionRepository managerGroupPermissionRepository;

    private MasterDataService service;

    @BeforeEach
    void setUp() {
        service = new MasterDataService(
                currentUserService,
                masterRepository,
                userRepository,
                managerGroupPermissionRepository
        );
    }

    @Test
    void employeeReceivesNoRoleSpecificGroupOrEmployeeOptions() {
        when(currentUserService.requireCurrentUser())
                .thenReturn(user("EMPLOYEE-1", UserRole.EMPLOYEE));

        var response = service.getMasterData();

        assertThat(response.groups()).isEmpty();
        assertThat(response.employees()).isEmpty();
    }

    @Test
    void managerWithoutPermissionsReceivesEmptyRoleSpecificOptions() {
        when(currentUserService.requireCurrentUser())
                .thenReturn(user("MANAGER-1", UserRole.MANAGER));
        when(managerGroupPermissionRepository.findGroupIds("MANAGER-1"))
                .thenReturn(List.of());

        var response = service.getMasterData();

        assertThat(response.groups()).isEmpty();
        assertThat(response.employees()).isEmpty();
    }

    @Test
    void administratorGroupNamesPreferNewestCurrentAndHistoricalCandidates() {
        when(currentUserService.requireCurrentUser())
                .thenReturn(user("ADMIN-1", UserRole.ADMIN));
        OffsetDateTime january =
                OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime february =
                OffsetDateTime.of(2026, 2, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        when(masterRepository.findCurrentGroupCandidates(List.of()))
                .thenReturn(List.of(
                        current("G1", "旧名称", january, "U-1"),
                        current("G1", "現在名称", february, "U-2"),
                        current("G2", "後順位", january, "U-9"),
                        current("G2", "先順位", january, "U-1")
                ));
        when(masterRepository.findHistoricalGroupCandidates(List.of()))
                .thenReturn(List.of(
                        historical("G1", "履歴名称", LocalDate.of(2026, 2, 1), "R-9"),
                        historical("H1", "古い履歴", LocalDate.of(2026, 1, 1), "R-1"),
                        historical("H1", "新しい履歴", LocalDate.of(2026, 2, 1), "R-2"),
                        historical("H2", "後順位履歴", LocalDate.of(2026, 3, 1), "R-9"),
                        historical("H2", "先順位履歴", LocalDate.of(2026, 3, 1), "R-1")
                ));
        when(userRepository.findAllEmployees())
                .thenReturn(List.of(user("EMPLOYEE-1", UserRole.EMPLOYEE)));

        var response = service.getMasterData();

        assertThat(response.groups())
                .extracting(group -> group.id() + ":" + group.name())
                .containsExactly(
                        "G1:現在名称",
                        "G2:先順位",
                        "H1:新しい履歴",
                        "H2:先順位履歴"
                );
        assertThat(response.employees()).hasSize(1);
    }

    private MasterRepository.CurrentGroupCandidate current(
            String groupId,
            String name,
            OffsetDateTime updatedAt,
            String userId
    ) {
        return new MasterRepository.CurrentGroupCandidate(
                groupId,
                name,
                updatedAt,
                userId
        );
    }

    private MasterRepository.HistoricalGroupCandidate historical(
            String groupId,
            String name,
            LocalDate date,
            String reportId
    ) {
        return new MasterRepository.HistoricalGroupCandidate(
                groupId,
                name,
                date,
                reportId
        );
    }

    private AppUser user(String userId, UserRole role) {
        OffsetDateTime now = OffsetDateTime.now();
        return new AppUser(
                userId,
                userId + "-EMPLOYEE",
                userId.toLowerCase(java.util.Locale.ROOT),
                "hash",
                "利用者 " + userId,
                role,
                role == UserRole.EMPLOYEE ? "GROUP-1" : null,
                role == UserRole.EMPLOYEE ? "第一グループ" : null,
                role == UserRole.EMPLOYEE ? "BREAK-001" : null,
                role == UserRole.EMPLOYEE ? "標準休憩" : null,
                role == UserRole.EMPLOYEE ? "WORKTIME-001" : null,
                role == UserRole.EMPLOYEE ? "標準勤務" : null,
                now,
                now
        );
    }
}
