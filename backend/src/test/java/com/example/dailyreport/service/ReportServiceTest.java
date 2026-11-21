package com.example.dailyreport.service;

import com.example.dailyreport.api.ApiDtos.ReportDetailResponse;
import com.example.dailyreport.api.ApiDtos.ReportItemRequest;
import com.example.dailyreport.api.ApiDtos.ReportRequest;
import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.ApprovalStatus;
import com.example.dailyreport.domain.BreakPeriod;
import com.example.dailyreport.domain.BreakType;
import com.example.dailyreport.domain.HolidayType;
import com.example.dailyreport.domain.MasterOption;
import com.example.dailyreport.domain.ReportData;
import com.example.dailyreport.domain.ReportSaveData;
import com.example.dailyreport.domain.ReportTimeCalculation;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.domain.WorkTimeType;
import com.example.dailyreport.exception.ApiException;
import com.example.dailyreport.repository.ManagerGroupPermissionRepository;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.ReportRepository;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.security.CurrentUserService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    private static final HolidayType WORKDAY =
            new HolidayType("WORKDAY", "通常勤務", true, true, 1, true);
    private static final HolidayType PAID_LEAVE =
            new HolidayType("PAID_LEAVE", "有給休暇", false, false, 3, true);
    private static final BreakType BREAK =
            new BreakType("BREAK-001", "標準休憩", 1, true, List.of(
                    new BreakPeriod(720, 780)
            ));
    private static final WorkTimeType WORK_TIME =
            new WorkTimeType("WORKTIME-001", "標準勤務", 540, 1080, 1320, 300, 1, true);
    private static final ReportTimeCalculation CALCULATION =
            new ReportTimeCalculation(60, 480, 480, 0, 0);

    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ManagerGroupPermissionRepository managerGroupPermissionRepository;
    @Mock
    private MasterRepository masterRepository;
    @Mock
    private ReportRepository reportRepository;
    @Mock
    private TimeCalculationService timeCalculationService;

    private ReportService service;

    @BeforeEach
    void setUp() {
        service = new ReportService(
                currentUserService,
                userRepository,
                managerGroupPermissionRepository,
                masterRepository,
                reportRepository,
                timeCalculationService
        );
    }

    @Test
    void updatesAnEditableReportAndReplacesItsWorkItems() {
        AppUser employee = employee();
        ReportData existing = report("REPORT-1", employee.userId(), ApprovalStatus.DRAFT);
        ReportRequest request = workdayRequest("2026-12-23", 480);
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee);
        when(reportRepository.findById("REPORT-1", true))
                .thenReturn(Optional.of(existing));
        when(reportRepository.findById("REPORT-1", false))
                .thenReturn(Optional.of(existing));
        stubValidPreparation();

        ReportDetailResponse response = service.update("REPORT-1", request);

        ArgumentCaptor<ReportSaveData> saved = ArgumentCaptor.forClass(ReportSaveData.class);
        verify(reportRepository).update(saved.capture());
        verify(reportRepository).replaceWorkItems(eq("REPORT-1"), any());
        assertThat(saved.getValue().reportDate()).isEqualTo(LocalDate.of(2026, 12, 23));
        assertThat(saved.getValue().remarks()).isEqualTo("更新");
        assertThat(response.reportId()).isEqualTo("REPORT-1");
        assertThat(response.canEdit()).isTrue();
    }

    @Test
    void rejectsUpdateAccessAndDuplicateOrLockedReports() {
        AppUser employee = employee();
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee);
        when(reportRepository.findById("OTHER", true)).thenReturn(Optional.of(
                report("OTHER", "EMPLOYEE-OTHER", ApprovalStatus.DRAFT)
        ));
        assertApiError(
                () -> service.update("OTHER", workdayRequest("2026-12-23", 480)),
                403,
                "FORBIDDEN",
                null
        );

        when(reportRepository.findById("PENDING", true)).thenReturn(Optional.of(
                report("PENDING", employee.userId(), ApprovalStatus.PENDING)
        ));
        assertApiError(
                () -> service.update("PENDING", workdayRequest("2026-12-23", 480)),
                409,
                "REPORT_NOT_EDITABLE",
                null
        );

        when(reportRepository.findById("DRAFT", true)).thenReturn(Optional.of(
                report("DRAFT", employee.userId(), ApprovalStatus.DRAFT)
        ));
        when(reportRepository.existsForEmployeeAndDate(
                employee.userId(),
                LocalDate.of(2026, 12, 23),
                "DRAFT"
        )).thenReturn(true);
        assertApiError(
                () -> service.update("DRAFT", workdayRequest("2026-12-23", 480)),
                409,
                "DUPLICATE_REPORT_DATE",
                "reportDate"
        );
    }

    @Test
    void translatesDatabaseConstraintFailuresForCreateAndUpdate() {
        AppUser employee = employee();
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee);
        stubValidPreparation();
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(reportRepository)
                .insert(any());

        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 480)),
                409,
                "DUPLICATE_REPORT_DATE",
                "reportDate"
        );

        ReportData existing = report("REPORT-2", employee.userId(), ApprovalStatus.REJECTED);
        when(reportRepository.findById("REPORT-2", true))
                .thenReturn(Optional.of(existing));
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(reportRepository)
                .update(any());
        assertApiError(
                () -> service.update("REPORT-2", workdayRequest("2026-12-24", 480)),
                409,
                "DUPLICATE_REPORT_DATE",
                "reportDate"
        );
    }

    @Test
    void validatesEmployeeConfigurationAndDateShapeBeforeSaving() {
        AppUser incomplete = new AppUser(
                "EMPLOYEE-X",
                "E900",
                "employee.x",
                "hash",
                "社員 X",
                UserRole.EMPLOYEE,
                null,
                null,
                null,
                null,
                null,
                null,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(incomplete);
        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 480)),
                400,
                "VALIDATION_ERROR",
                "group"
        );

        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee());
        assertApiError(
                () -> service.create(workdayRequest("2026-02-30", 480)),
                400,
                "VALIDATION_ERROR",
                "reportDate"
        );
    }

    @Test
    void validatesHolidayRulesAndMissingTimes() {
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee());
        when(reportRepository.existsForEmployeeAndDate(
                anyString(),
                any(LocalDate.class),
                isNull()
        )).thenReturn(false);
        when(masterRepository.findHolidayType("UNKNOWN")).thenReturn(Optional.empty());
        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "UNKNOWN", null, null, List.of()
                )),
                400,
                "VALIDATION_ERROR",
                "holidayType"
        );

        HolidayType custom = new HolidayType("CUSTOM", "独自区分", true, true, 2, true);
        when(masterRepository.findHolidayType("CUSTOM")).thenReturn(Optional.of(custom));
        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "CUSTOM", "09:00", "18:00", oneItem(480)
                )),
                400,
                "VALIDATION_ERROR",
                "holidayType"
        );

        when(masterRepository.findHolidayType("PAID_LEAVE"))
                .thenReturn(Optional.of(PAID_LEAVE));
        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "PAID_LEAVE", null, null, oneItem(60)
                )),
                400,
                "VALIDATION_ERROR",
                "workItems"
        );

        when(masterRepository.findHolidayType("WORKDAY"))
                .thenReturn(Optional.of(WORKDAY));
        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "WORKDAY", null, null, oneItem(480)
                )),
                400,
                "VALIDATION_ERROR",
                "startTime"
        );
    }

    @Test
    void validatesTimeOrderingRequiredItemsAndTimeParsing() {
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee());
        stubValidHolidayAndNoDuplicate();

        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "WORKDAY", "18:00", "18:00", oneItem(1)
                )),
                400,
                "VALIDATION_ERROR",
                "endTime"
        );
        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "WORKDAY", "09:00", "18:00", List.of()
                )),
                400,
                "VALIDATION_ERROR",
                "workItems"
        );
        assertApiError(
                () -> service.create(request(
                        "2026-12-23", "WORKDAY", "not-a-time", "18:00", oneItem(480)
                )),
                400,
                "VALIDATION_ERROR",
                "startTime"
        );
    }

    @Test
    void validatesEmployeeMastersWorkItemsAndCalculatedTotal() {
        when(currentUserService.requireRole(UserRole.EMPLOYEE)).thenReturn(employee());
        stubValidHolidayAndNoDuplicate();
        when(masterRepository.findBreakType("BREAK-001")).thenReturn(Optional.empty());
        when(masterRepository.findWorkTimeType("WORKTIME-001"))
                .thenReturn(Optional.of(WORK_TIME));
        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 480)),
                400,
                "VALIDATION_ERROR",
                "breakType"
        );

        when(masterRepository.findBreakType("BREAK-001")).thenReturn(Optional.of(BREAK));
        when(masterRepository.findWorkTimeType("WORKTIME-001"))
                .thenReturn(Optional.empty());
        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 480)),
                400,
                "VALIDATION_ERROR",
                "workTimeType"
        );

        when(masterRepository.findWorkTimeType("WORKTIME-001"))
                .thenReturn(Optional.of(WORK_TIME));
        when(timeCalculationService.calculate(540, 1080, BREAK, WORK_TIME))
                .thenReturn(new ReportTimeCalculation(540, 0, 0, 0, 0));
        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 480)),
                400,
                "VALIDATION_ERROR",
                "startTime"
        );

        when(timeCalculationService.calculate(540, 1080, BREAK, WORK_TIME))
                .thenReturn(CALCULATION);
        when(masterRepository.findEnabledProjects()).thenReturn(List.of());
        when(masterRepository.findEnabledWorkCategories()).thenReturn(List.of());
        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 480)),
                400,
                "VALIDATION_ERROR",
                "workItems[0].projectId"
        );

        when(masterRepository.findEnabledProjects())
                .thenReturn(List.of(new MasterOption(
                        "PROJECT-001", "案件", 1, true
                )));
        when(masterRepository.findEnabledWorkCategories())
                .thenReturn(List.of(new MasterOption(
                        "CATEGORY-001", "分類", 1, true
                )));
        assertApiError(
                () -> service.create(workdayRequest("2026-12-23", 479)),
                400,
                "VALIDATION_ERROR",
                "workItems"
        );
    }

    @Test
    void validatesSearchShapePeriodAndStatusBranches() {
        when(currentUserService.requireCurrentUser()).thenReturn(employee());

        assertSearchError(Map.of("unknown", new String[]{"value"}), "unknown");
        assertSearchError(Map.of("month", new String[]{"2026-12", "2027-01"}), "month");
        Map<String, String[]> nullValue = new LinkedHashMap<>();
        nullValue.put("month", null);
        assertSearchError(nullValue, "month");
        assertSearchError(Map.of("month", new String[]{""}), "month");
        assertSearchError(Map.of(
                "month", new String[]{"2026-12"},
                "from", new String[]{"2026-12-01"}
        ), "month");
        assertSearchError(Map.of("from", new String[]{"2026-12-01"}), "from");
        assertSearchError(Map.of("month", new String[]{"2026-13"}), "month");
        assertSearchError(Map.of(
                "from", new String[]{"invalid"},
                "to", new String[]{"2026-12-31"}
        ), "from");
        assertSearchError(Map.of(
                "from", new String[]{"2026-12-31"},
                "to", new String[]{"2026-12-01"}
        ), "to");
        assertSearchError(Map.of(
                "from", new String[]{"2025-01-01"},
                "to", new String[]{"2026-12-31"}
        ), "from");
        assertSearchError(Map.of(
                "employeeId", new String[]{"E".repeat(21)}
        ), "employeeId");
        assertSearchError(Map.of(
                "approvalStatus", new String[]{"UNKNOWN"}
        ), "approvalStatus");
    }

    @Test
    void validatesHolidaySearchAndUsesCurrentMonthWhenNoPeriodIsGiven() {
        when(currentUserService.requireCurrentUser()).thenReturn(employee());
        when(masterRepository.findHolidayType("UNKNOWN")).thenReturn(Optional.empty());
        assertSearchError(Map.of(
                "holidayType", new String[]{"UNKNOWN"}
        ), "holidayType");

        when(masterRepository.findHolidayType("CUSTOM")).thenReturn(Optional.of(
                new HolidayType("CUSTOM", "独自", true, true, 1, true)
        ));
        assertSearchError(Map.of(
                "holidayType", new String[]{"CUSTOM"}
        ), "holidayType");

        when(reportRepository.search(any())).thenReturn(List.of());
        assertThat(service.search(Map.of())).isEmpty();
    }

    @Test
    void enforcesEmployeeManagerAndAdministratorSearchScopes() {
        AppUser employee = employee();
        when(currentUserService.requireCurrentUser()).thenReturn(employee);
        assertSearchStatus(
                Map.of("groupId", new String[]{"GROUP-1"}),
                403
        );
        assertSearchStatus(
                Map.of("employeeId", new String[]{"E999"}),
                403
        );

        AppUser manager = user(
                "MANAGER-1",
                "M001",
                UserRole.MANAGER,
                null,
                null,
                null,
                null
        );
        when(currentUserService.requireCurrentUser()).thenReturn(manager);
        when(managerGroupPermissionRepository.findGroupIds("MANAGER-1"))
                .thenReturn(List.of("GROUP-1"));
        assertSearchStatus(
                Map.of("groupId", new String[]{"GROUP-2"}),
                403
        );
        when(userRepository.findEmployeeByEmployeeId("E999"))
                .thenReturn(Optional.empty());
        assertSearchStatus(
                Map.of("employeeId", new String[]{"E999"}),
                403
        );

        AppUser admin = user(
                "ADMIN-1",
                "A001",
                UserRole.ADMIN,
                null,
                null,
                null,
                null
        );
        when(currentUserService.requireCurrentUser()).thenReturn(admin);
        when(reportRepository.groupIdExists("MISSING")).thenReturn(false);
        assertSearchStatus(
                Map.of("groupId", new String[]{"MISSING"}),
                403
        );
        when(userRepository.findEmployeeByEmployeeId("E001"))
                .thenReturn(Optional.of(employee));
        when(reportRepository.search(any())).thenReturn(List.of());
        assertThat(service.search(Map.of(
                "employeeId", new String[]{"E001"}
        ))).isEmpty();
    }

    @Test
    void reportsMissingAndForbiddenDetails() {
        when(currentUserService.requireCurrentUser()).thenReturn(employee());
        when(reportRepository.findById("MISSING", false)).thenReturn(Optional.empty());
        assertApiError(
                () -> service.getDetail("MISSING"),
                404,
                "NOT_FOUND",
                null
        );

        when(reportRepository.findById("OTHER", false)).thenReturn(Optional.of(
                report("OTHER", "EMPLOYEE-OTHER", ApprovalStatus.DRAFT)
        ));
        assertApiError(
                () -> service.getDetail("OTHER"),
                403,
                "FORBIDDEN",
                null
        );
    }

    private void stubValidPreparation() {
        stubValidHolidayAndNoDuplicate();
        when(masterRepository.findBreakType("BREAK-001")).thenReturn(Optional.of(BREAK));
        when(masterRepository.findWorkTimeType("WORKTIME-001"))
                .thenReturn(Optional.of(WORK_TIME));
        when(timeCalculationService.calculate(540, 1080, BREAK, WORK_TIME))
                .thenReturn(CALCULATION);
        when(masterRepository.findEnabledProjects()).thenReturn(List.of(
                new MasterOption("PROJECT-001", "案件", 1, true)
        ));
        when(masterRepository.findEnabledWorkCategories()).thenReturn(List.of(
                new MasterOption("CATEGORY-001", "分類", 1, true)
        ));
    }

    private void stubValidHolidayAndNoDuplicate() {
        when(masterRepository.findHolidayType("WORKDAY"))
                .thenReturn(Optional.of(WORKDAY));
        when(reportRepository.existsForEmployeeAndDate(
                anyString(),
                any(LocalDate.class),
                nullable(String.class)
        )).thenReturn(false);
    }

    private ReportRequest workdayRequest(String date, int workMinutes) {
        return request(
                date,
                "WORKDAY",
                "09:00",
                "18:00",
                oneItem(workMinutes)
        );
    }

    private ReportRequest request(
            String date,
            String holidayType,
            String start,
            String end,
            List<ReportItemRequest> items
    ) {
        return new ReportRequest(date, holidayType, start, end, "更新", items);
    }

    private List<ReportItemRequest> oneItem(int workMinutes) {
        return List.of(new ReportItemRequest(
                "PROJECT-001",
                "CATEGORY-001",
                workMinutes
        ));
    }

    private AppUser employee() {
        return user(
                "EMPLOYEE-1",
                "E001",
                UserRole.EMPLOYEE,
                "GROUP-1",
                "第一開発グループ",
                "BREAK-001",
                "WORKTIME-001"
        );
    }

    private AppUser user(
            String userId,
            String employeeId,
            UserRole role,
            String groupId,
            String groupName,
            String breakTypeId,
            String workTimeTypeId
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        return new AppUser(
                userId,
                employeeId,
                employeeId.toLowerCase(java.util.Locale.ROOT),
                "hash",
                "利用者 " + employeeId,
                role,
                groupId,
                groupName,
                breakTypeId,
                breakTypeId == null ? null : "標準休憩",
                workTimeTypeId,
                workTimeTypeId == null ? null : "標準勤務",
                now,
                now
        );
    }

    private ReportData report(
            String reportId,
            String employeeUserId,
            ApprovalStatus approvalStatus
    ) {
        return new ReportData(
                reportId,
                employeeUserId,
                "E001",
                "社員 一",
                "GROUP-1",
                "第一開発グループ",
                LocalDate.of(2026, 12, 22),
                "WORKDAY",
                "通常勤務",
                "BREAK-001",
                "標準休憩",
                "WORKTIME-001",
                "標準勤務",
                540,
                1080,
                60,
                480,
                480,
                0,
                0,
                "実装",
                approvalStatus,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "ignored",
                480
        );
    }

    private void assertSearchError(Map<String, String[]> parameters, String field) {
        assertApiError(
                () -> service.search(parameters),
                400,
                "VALIDATION_ERROR",
                field
        );
    }

    private void assertSearchStatus(Map<String, String[]> parameters, int status) {
        assertThatThrownBy(() -> service.search(parameters))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.status().value()).isEqualTo(status)
                );
    }

    private void assertApiError(
            ThrowingCallable action,
            int status,
            String code,
            String field
    ) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status().value()).isEqualTo(status);
                    assertThat(exception.code()).isEqualTo(code);
                    if (field != null) {
                        assertThat(exception.fieldErrors()).containsKey(field);
                    }
                });
    }
}
