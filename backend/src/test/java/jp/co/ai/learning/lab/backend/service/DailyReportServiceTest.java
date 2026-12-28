package jp.co.ai.learning.lab.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.error.ApiConflictException;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypeEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypePeriodEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.HolidayTypeEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.ProjectEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkCategoryEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkTimeTypeEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.BreakTypePeriodRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.BreakTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.DailyReportRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.DailyReportWorkItemRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.HolidayTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.ProjectRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.WorkCategoryRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.WorkTimeTypeRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSearchRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSummaryResponse;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportUpsertRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportWorkItemRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

/** 日報サービスの検索・登録・更新を検証します。 */
@ExtendWith(MockitoExtension.class)
class DailyReportServiceTest {

  @Mock private DailyReportRepository dailyReportRepository;
  @Mock private DailyReportWorkItemRepository dailyReportWorkItemRepository;
  @Mock private UserRepository userRepository;
  @Mock private HolidayTypeRepository holidayTypeRepository;
  @Mock private BreakTypeRepository breakTypeRepository;
  @Mock private BreakTypePeriodRepository breakTypePeriodRepository;
  @Mock private WorkTimeTypeRepository workTimeTypeRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private WorkCategoryRepository workCategoryRepository;
  @Mock private AuthorizationService authorizationService;

  private DailyReportService service;

  /** テスト対象を初期化します。 */
  @BeforeEach
  void setUp() {
    service = new DailyReportService(
        dailyReportRepository,
        dailyReportWorkItemRepository,
        userRepository,
        holidayTypeRepository,
        breakTypeRepository,
        breakTypePeriodRepository,
        workTimeTypeRepository,
        projectRepository,
        workCategoryRepository,
        authorizationService);
  }

  /** 開始日のみ指定した検索を受け付けることを検証します。 */
  @Test
  void search_acceptsFromOnly() {
    when(dailyReportRepository.findAll(
        org.mockito.ArgumentMatchers.<Specification<DailyReportEntity>>any(),
        any(Sort.class))).thenReturn(List.of());

    DailyReportSearchRequest request = new DailyReportSearchRequest(
        null, LocalDate.of(2026, 12, 1), null, null, null, null, null);
    AppPrincipal admin = principal(UserRole.ADMIN, "ADMIN-001");

    List<DailyReportSummaryResponse> result = service.search(request, admin);

    assertTrue(result.isEmpty());
    verify(dailyReportRepository).findAll(
        org.mockito.ArgumentMatchers.<Specification<DailyReportEntity>>any(),
        any(Sort.class));
  }

  /** 終了日のみ指定した検索を受け付けることを検証します。 */
  @Test
  void search_acceptsToOnly() {
    when(dailyReportRepository.findAll(
        org.mockito.ArgumentMatchers.<Specification<DailyReportEntity>>any(),
        any(Sort.class))).thenReturn(List.of());

    DailyReportSearchRequest request = new DailyReportSearchRequest(
        null, null, LocalDate.of(2026, 12, 31), null, null, null, null);
    AppPrincipal admin = principal(UserRole.ADMIN, "ADMIN-001");

    assertTrue(service.search(request, admin).isEmpty());
  }

  /** 検索期間の逆転を拒否することを検証します。 */
  @Test
  void search_rejectsFromAfterTo() {
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        null, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 1), null, null, null, null);

    ApiValidationException ex = assertThrows(
        ApiValidationException.class, () -> service.search(request, principal(UserRole.ADMIN, "ADMIN-001")));

    assertEquals("from", ex.errors().getFirst().field());
  }

  /** 366日を含めた検索期間の最大フル桁を受け付けることを検証します。 */
  @Test
  void search_acceptsMaximumRange() {
    when(dailyReportRepository.findAll(
        org.mockito.ArgumentMatchers.<Specification<DailyReportEntity>>any(),
        any(Sort.class))).thenReturn(List.of());
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        null, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), null, null, null, null);

    assertTrue(service.search(request, principal(UserRole.ADMIN, "ADMIN-001")).isEmpty());
  }

  /** 366日超の検索期間を拒否することを検証します。 */
  @Test
  void search_rejectsTooLongRange() {
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        null, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 3), null, null, null, null);

    ApiValidationException ex = assertThrows(
        ApiValidationException.class, () -> service.search(request, principal(UserRole.ADMIN, "ADMIN-001")));

    assertEquals("to", ex.errors().getFirst().field());
  }

  /** 上長の閲覧グループが空なら結果も空になることを検証します。 */
  @Test
  void search_returnsEmptyWhenManagerHasNoGroups() {
    AppPrincipal manager = principal(UserRole.MANAGER, "MGR-001");
    when(authorizationService.managerGroupIds(manager)).thenReturn(Set.of());
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        YearMonth.of(2026, 12), null, null, null, null, null, null);

    assertTrue(service.search(request, manager).isEmpty());
    verify(dailyReportRepository, never()).findAll(
        org.mockito.ArgumentMatchers.<Specification<DailyReportEntity>>any(),
        any(Sort.class));
  }

  /** 上長が権限外グループを指定した検索を拒否することを検証します。 */
  @Test
  void search_rejectsOutOfScopeGroupForManager() {
    AppPrincipal manager = principal(UserRole.MANAGER, "MGR-001");
    when(authorizationService.managerGroupIds(manager)).thenReturn(Set.of("G-001"));
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        YearMonth.of(2026, 12), null, null, null, "G-999", null, null);

    assertThrows(AccessDeniedException.class, () -> service.search(request, manager));
  }

  /** 社員ロールでの検索候補取得を拒否することを検証します。 */
  @Test
  void getSearchOptions_rejectsEmployee() {
    assertThrows(AccessDeniedException.class, () -> service.getSearchOptions(principal(UserRole.EMPLOYEE, "EMP-001")));
  }

  /** 上長向け検索候補が対象グループに限定されることを検証します。 */
  @Test
  void getSearchOptions_forManagerContainsScopedGroupsAndEmployees() {
    AppPrincipal manager = principal(UserRole.MANAGER, "MGR-001");
    when(authorizationService.managerGroupIds(manager)).thenReturn(Set.of("G-001"));
    when(holidayTypeRepository.findAllByOrderByDisplayOrderAscHolidayTypeAsc()).thenReturn(List.of(holiday("WORK", true, true)));
    when(userRepository.findByGroupIdIn(List.of("G-001"))).thenReturn(List.of(employee("EMP-1", "E001", "G-001", "開発一課")));

    DailyReportEntity historical = new DailyReportEntity();
    historical.setReportId("R-OLD");
    historical.setGroupId("G-001");
    historical.setGroupName("開発一課");
    historical.setReportDate(LocalDate.of(2026, 11, 1));
    when(dailyReportRepository.findAll()).thenReturn(List.of(historical));

    var options = service.getSearchOptions(manager);

    assertEquals(1, options.groups().size());
    assertEquals("G-001", options.groups().getFirst().id());
    assertEquals(1, options.employees().size());
    assertEquals("E001", options.employees().getFirst().id());
  }

  /** 同日重複の日報登録を拒否することを検証します。 */
  @Test
  void create_rejectsConflict() {
    AppPrincipal employeePrincipal = principal(UserRole.EMPLOYEE, "EMP-1");
    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 10), "WORK", "09:00", "18:00", "備考", List.of());
    when(userRepository.findById("EMP-1")).thenReturn(Optional.of(employee("EMP-1", "E001", "G-001", "開発一課")));
    when(dailyReportRepository.findByEmployeeUserIdAndReportDate("EMP-1", LocalDate.of(2026, 12, 10)))
        .thenReturn(Optional.of(new DailyReportEntity()));

    assertThrows(ApiConflictException.class, () -> service.create(request, employeePrincipal));
  }

  /** 休暇日の登録で勤務時間が0として保存されることを検証します。 */
  @Test
  void create_setsZeroWorkForNonWorkday() {
    AppPrincipal employeePrincipal = principal(UserRole.EMPLOYEE, "EMP-1");
    UserEntity employee = employee("EMP-1", "E001", "G-001", "開発一課");
    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 24), "PAID", null, null, "  ", List.of());

    when(userRepository.findById("EMP-1")).thenReturn(Optional.of(employee));
    when(dailyReportRepository.findByEmployeeUserIdAndReportDate("EMP-1", LocalDate.of(2026, 12, 24)))
        .thenReturn(Optional.empty());
    when(holidayTypeRepository.findById("PAID")).thenReturn(Optional.of(holiday("PAID", false, true)));
    when(dailyReportRepository.save(any(DailyReportEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    when(projectRepository.findAll()).thenReturn(List.of());
    when(workCategoryRepository.findAll()).thenReturn(List.of());
    when(holidayTypeRepository.findById("PAID")).thenReturn(Optional.of(holiday("PAID", false, true)));
    when(dailyReportWorkItemRepository.findByReportIdOrderByDisplayOrderAsc(anyString())).thenReturn(List.of());

    var response = service.create(request, employeePrincipal);
    ArgumentCaptor<DailyReportEntity> captor = ArgumentCaptor.forClass(DailyReportEntity.class);
    verify(dailyReportRepository).save(captor.capture());

    assertEquals(0, captor.getValue().getWorkMinutes());
    assertNull(captor.getValue().getStartTimeMinutes());
    assertNull(response.startTime());
    assertNull(response.remarks());
  }

  /** 平日の登録で内訳時間と休憩時間が計算されることを検証します。 */
  @Test
  void create_calculatesWorkMinutesBreakdown() {
    AppPrincipal employeePrincipal = principal(UserRole.EMPLOYEE, "EMP-1");
    UserEntity employee = employee("EMP-1", "E001", "G-001", "開発一課");
    employee.setBreakTypeId("B1");
    employee.setWorkTimeTypeId("WT1");

    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 10),
        "WORK",
        "09:00",
        "18:00",
        "作業あり",
        List.of(new DailyReportWorkItemRequest("P1", "C1", 480)));

    when(userRepository.findById("EMP-1")).thenReturn(Optional.of(employee));
    when(dailyReportRepository.findByEmployeeUserIdAndReportDate("EMP-1", LocalDate.of(2026, 12, 10)))
        .thenReturn(Optional.empty());
    when(holidayTypeRepository.findById("WORK")).thenReturn(Optional.of(holiday("WORK", true, true)));
    when(projectRepository.findById("P1")).thenReturn(Optional.of(project("P1")));
    when(workCategoryRepository.findById("C1")).thenReturn(Optional.of(workCategory("C1")));
    when(breakTypeRepository.findByBreakTypeIdAndEnabledTrue("B1")).thenReturn(Optional.of(breakType("B1")));
    when(breakTypePeriodRepository.findByIdBreakTypeIdOrderByIdDisplayOrderAsc("B1"))
        .thenReturn(List.of(breakPeriod(720, 780)));
    when(workTimeTypeRepository.findByWorkTimeTypeIdAndEnabledTrue("WT1")).thenReturn(Optional.of(workTimeType()));
    when(dailyReportRepository.save(any(DailyReportEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    when(projectRepository.findAll()).thenReturn(List.of(project("P1")));
    when(workCategoryRepository.findAll()).thenReturn(List.of(workCategory("C1")));
    when(dailyReportWorkItemRepository.findByReportIdOrderByDisplayOrderAsc(anyString())).thenReturn(List.of());

    var response = service.create(request, employeePrincipal);
    ArgumentCaptor<DailyReportEntity> captor = ArgumentCaptor.forClass(DailyReportEntity.class);
    verify(dailyReportRepository).save(captor.capture());

    assertEquals(60, captor.getValue().getBreakMinutes());
    assertEquals(480, captor.getValue().getWorkMinutes());
    assertEquals(420, captor.getValue().getRegularWorkMinutes());
    assertEquals(60, captor.getValue().getOvertimeWorkMinutes());
    assertEquals(0, captor.getValue().getNightWorkMinutes());
    assertEquals("09:00", response.startTime());
    verify(dailyReportWorkItemRepository).save(any());
  }

  /** 勤務不可の休日区分で勤務入力を拒否することを検証します。 */
  @Test
  void create_rejectsWorkInputForDisallowedHolidayType() {
    AppPrincipal employeePrincipal = principal(UserRole.EMPLOYEE, "EMP-1");
    UserEntity employee = employee("EMP-1", "E001", "G-001", "開発一課");
    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 25), "OFF", "09:00", "10:00", null, List.of());

    when(userRepository.findById("EMP-1")).thenReturn(Optional.of(employee));
    when(dailyReportRepository.findByEmployeeUserIdAndReportDate("EMP-1", LocalDate.of(2026, 12, 25)))
        .thenReturn(Optional.empty());
    when(holidayTypeRepository.findById("OFF")).thenReturn(Optional.of(holiday("OFF", false, false)));

    assertThrows(ApiValidationException.class, () -> service.create(request, employeePrincipal));
  }

  /** 編集不可の承認状態の日報更新を拒否することを検証します。 */
  @Test
  void update_rejectsNonEditableStatus() {
    AppPrincipal employeePrincipal = principal(UserRole.EMPLOYEE, "EMP-1");
    DailyReportEntity report = new DailyReportEntity();
    report.setReportId("R-1");
    report.setEmployeeUserId("EMP-1");
    report.setApprovalStatus(ApprovalStatus.APPROVED);
    when(dailyReportRepository.findById("R-1")).thenReturn(Optional.of(report));
    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 10), "WORK", "09:00", "18:00", null, List.of());

    assertThrows(ApiConflictException.class, () -> service.update("R-1", request, employeePrincipal));
  }

  /** 更新時の同日重複を拒否することを検証します。 */
  @Test
  void update_rejectsDateConflict() {
    AppPrincipal employeePrincipal = principal(UserRole.EMPLOYEE, "EMP-1");
    DailyReportEntity report = new DailyReportEntity();
    report.setReportId("R-1");
    report.setEmployeeUserId("EMP-1");
    report.setApprovalStatus(ApprovalStatus.DRAFT);
    when(dailyReportRepository.findById("R-1")).thenReturn(Optional.of(report));
    when(dailyReportRepository.existsByEmployeeUserIdAndReportDateAndReportIdNot(
        "EMP-1", LocalDate.of(2026, 12, 10), "R-1")).thenReturn(true);
    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 10), "WORK", "09:00", "18:00", null, List.of());

    assertThrows(ApiConflictException.class, () -> service.update("R-1", request, employeePrincipal));
  }

  /** 認証主体を生成します。 */
  private AppPrincipal principal(UserRole role, String userId) {
    return new AppPrincipal(userId, "login-" + userId, "EMP-" + userId, "利用者", "pw", role);
  }

  /** 社員エンティティを生成します。 */
  private UserEntity employee(String userId, String employeeId, String groupId, String groupName) {
    UserEntity entity = new UserEntity();
    entity.setUserId(userId);
    entity.setEmployeeId(employeeId);
    entity.setLoginId("login-" + userId);
    entity.setPasswordHash("hash");
    entity.setUserName("社員");
    entity.setUserRole(UserRole.EMPLOYEE);
    entity.setGroupId(groupId);
    entity.setGroupName(groupName);
    return entity;
  }

  /** 休日種別エンティティを生成します。 */
  private HolidayTypeEntity holiday(String type, boolean requiresWorkTime, boolean allowsWorkItems) {
    HolidayTypeEntity entity = new HolidayTypeEntity();
    entity.setHolidayType(type);
    entity.setHolidayTypeName(type + "名");
    entity.setRequiresWorkTime(requiresWorkTime);
    entity.setAllowsWorkItems(allowsWorkItems);
    entity.setEnabled(true);
    entity.setDisplayOrder(1);
    return entity;
  }

  /** 案件エンティティを生成します。 */
  private ProjectEntity project(String id) {
    ProjectEntity entity = new ProjectEntity();
    entity.setProjectId(id);
    entity.setProjectName("案件");
    entity.setDisplayOrder(1);
    entity.setEnabled(true);
    return entity;
  }

  /** 作業分類エンティティを生成します。 */
  private WorkCategoryEntity workCategory(String id) {
    WorkCategoryEntity entity = new WorkCategoryEntity();
    entity.setWorkCategoryId(id);
    entity.setWorkCategoryName("分類");
    entity.setDisplayOrder(1);
    entity.setEnabled(true);
    return entity;
  }

  /** 休憩種別エンティティを生成します。 */
  private BreakTypeEntity breakType(String id) {
    BreakTypeEntity entity = new BreakTypeEntity();
    entity.setBreakTypeId(id);
    entity.setBreakTypeName("標準休憩");
    entity.setDisplayOrder(1);
    entity.setEnabled(true);
    return entity;
  }

  /** 休憩時間帯エンティティを生成します。 */
  private BreakTypePeriodEntity breakPeriod(int start, int end) {
    BreakTypePeriodEntity entity = new BreakTypePeriodEntity();
    entity.setStartMinutes(start);
    entity.setEndMinutes(end);
    return entity;
  }

  /** 勤務時間種別エンティティを生成します。 */
  private WorkTimeTypeEntity workTimeType() {
    WorkTimeTypeEntity entity = new WorkTimeTypeEntity();
    entity.setWorkTimeTypeId("WT1");
    entity.setWorkTimeTypeName("通常勤務");
    entity.setRegularStartMinutes(540);
    entity.setRegularEndMinutes(1020);
    entity.setNightStartMinutes(1320);
    entity.setNightEndMinutes(300);
    entity.setDisplayOrder(1);
    entity.setEnabled(true);
    return entity;
  }
}
