package jp.co.ai.learning.lab.backend.service;

import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.error.ApiConflictException;
import jp.co.ai.learning.lab.backend.error.ApiFieldError;
import jp.co.ai.learning.lab.backend.error.ApiNotFoundException;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypeEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.BreakTypePeriodEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportWorkItemEntity;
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
import jp.co.ai.learning.lab.backend.web.dto.master.HolidayTypeOption;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportResponse;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSearchRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSummaryResponse;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportUpsertRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportWorkItemRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportWorkItemResponse;
import jp.co.ai.learning.lab.backend.web.dto.report.SearchOptionsResponse;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class DailyReportService {

  private final DailyReportRepository dailyReportRepository;
  private final DailyReportWorkItemRepository dailyReportWorkItemRepository;
  private final UserRepository userRepository;
  private final HolidayTypeRepository holidayTypeRepository;
  private final BreakTypeRepository breakTypeRepository;
  private final BreakTypePeriodRepository breakTypePeriodRepository;
  private final WorkTimeTypeRepository workTimeTypeRepository;
  private final ProjectRepository projectRepository;
  private final WorkCategoryRepository workCategoryRepository;
  private final AuthorizationService authorizationService;

  public DailyReportService(
      DailyReportRepository dailyReportRepository,
      DailyReportWorkItemRepository dailyReportWorkItemRepository,
      UserRepository userRepository,
      HolidayTypeRepository holidayTypeRepository,
      BreakTypeRepository breakTypeRepository,
      BreakTypePeriodRepository breakTypePeriodRepository,
      WorkTimeTypeRepository workTimeTypeRepository,
      ProjectRepository projectRepository,
      WorkCategoryRepository workCategoryRepository,
      AuthorizationService authorizationService) {
    this.dailyReportRepository = dailyReportRepository;
    this.dailyReportWorkItemRepository = dailyReportWorkItemRepository;
    this.userRepository = userRepository;
    this.holidayTypeRepository = holidayTypeRepository;
    this.breakTypeRepository = breakTypeRepository;
    this.breakTypePeriodRepository = breakTypePeriodRepository;
    this.workTimeTypeRepository = workTimeTypeRepository;
    this.projectRepository = projectRepository;
    this.workCategoryRepository = workCategoryRepository;
    this.authorizationService = authorizationService;
  }

  public List<DailyReportSummaryResponse> search(DailyReportSearchRequest request, AppPrincipal principal) {
    validateSearchRequest(request, principal);
    LocalDate[] range = resolveDateRange(request.month(), request.from(), request.to());
    Specification<DailyReportEntity> spec = Specification.where(null);
    if (range[0] != null) {
      spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("reportDate"), range[0]));
    }
    if (range[1] != null) {
      spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("reportDate"), range[1]));
    }
    if (request.status() != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("approvalStatus"), request.status()));
    }
    if (request.holidayType() != null && !request.holidayType().isBlank()) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("holidayType"), request.holidayType()));
    }
    if (request.employeeId() != null && !request.employeeId().isBlank()) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("employeeId"), request.employeeId()));
    }
    if (request.groupId() != null && !request.groupId().isBlank()) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("groupId"), request.groupId()));
    }

    switch (principal.role()) {
      case EMPLOYEE -> spec = spec.and((root, query, cb) -> cb.equal(root.get("employeeUserId"), principal.userId()));
      case MANAGER -> {
        Set<String> groups = authorizationService.managerGroupIds(principal);
        if (groups.isEmpty()) {
          return List.of();
        }
        spec = spec.and((root, query, cb) -> root.get("groupId").in(groups));
      }
      case ADMIN -> {
      }
      default -> throw new AccessDeniedException("Unsupported role");
    }

    Sort sort = Sort.by(
        Sort.Order.desc("reportDate"),
        Sort.Order.asc("employeeId"),
        Sort.Order.asc("reportId"));

    return dailyReportRepository.findAll(spec, sort).stream()
        .map(row -> new DailyReportSummaryResponse(
            row.getReportId(),
            row.getEmployeeUserId(),
            row.getEmployeeId(),
            row.getEmployeeName(),
            row.getGroupId(),
            row.getGroupName(),
            row.getReportDate(),
            row.getHolidayType(),
            row.getWorkMinutes(),
            row.getApprovalStatus(),
            isEditableByPrincipal(principal, row)))
        .toList();
  }

  public DailyReportResponse getById(String reportId, AppPrincipal principal) {
    DailyReportEntity report = dailyReportRepository.findById(reportId)
        .orElseThrow(() -> new ApiNotFoundException("Daily report not found"));
    if (!authorizationService.canView(principal, report)) {
      throw new AccessDeniedException("Daily report is out of permission scope");
    }
    return mapToResponse(report, principal);
  }

  public DailyReportResponse getByDate(LocalDate date, AppPrincipal principal) {
    if (principal.role() != UserRole.EMPLOYEE) {
      throw new AccessDeniedException("Only employees can read report by date");
    }
    DailyReportEntity report = dailyReportRepository.findByEmployeeUserIdAndReportDate(principal.userId(), date)
        .orElseThrow(() -> new ApiNotFoundException("Daily report not found"));
    return mapToResponse(report, principal);
  }

  @Transactional
  public DailyReportResponse create(DailyReportUpsertRequest request, AppPrincipal principal) {
    authorizationService.requireEmployee(principal);
    UserEntity employee = userRepository.findById(principal.userId())
        .orElseThrow(() -> new ApiNotFoundException("User not found"));
    if (dailyReportRepository.findByEmployeeUserIdAndReportDate(principal.userId(), request.reportDate()).isPresent()) {
      throw new ApiConflictException("A report for the same employee and date already exists");
    }

    ReportCalculation calculation = validateAndCalculate(request, employee);
    DailyReportEntity entity = new DailyReportEntity();
    entity.setReportId(UUID.randomUUID().toString());
    entity.setEmployeeUserId(employee.getUserId());
    entity.setEmployeeId(employee.getEmployeeId());
    entity.setEmployeeName(employee.getUserName());
    entity.setGroupId(required(employee.getGroupId(), "groupId"));
    entity.setGroupName(required(employee.getGroupName(), "groupName"));
    entity.setReportDate(request.reportDate());
    entity.setHolidayType(calculation.holidayType().getHolidayType());
    applyCalculation(entity, calculation);
    entity.setRemarks(normalizeRemarks(request.remarks()));
    entity.setApprovalStatus(ApprovalStatus.DRAFT);
    dailyReportRepository.save(entity);
    replaceWorkItems(entity.getReportId(), request.workItems());
    return mapToResponse(entity, principal);
  }

  @Transactional
  public DailyReportResponse update(String reportId, DailyReportUpsertRequest request, AppPrincipal principal) {
    DailyReportEntity entity = dailyReportRepository.findById(reportId)
        .orElseThrow(() -> new ApiNotFoundException("Daily report not found"));

    if (principal.role() != UserRole.EMPLOYEE || !principal.userId().equals(entity.getEmployeeUserId())) {
      throw new AccessDeniedException("Only the owner employee can update");
    }
    if (!entity.getApprovalStatus().editableByEmployee()) {
      throw new ApiConflictException("Only DRAFT/REJECTED reports can be edited");
    }
    if (dailyReportRepository.existsByEmployeeUserIdAndReportDateAndReportIdNot(
        principal.userId(), request.reportDate(), reportId)) {
      throw new ApiConflictException("A report for the same employee and date already exists");
    }

    UserEntity employee = userRepository.findById(principal.userId())
        .orElseThrow(() -> new ApiNotFoundException("User not found"));
    ReportCalculation calculation = validateAndCalculate(request, employee);

    entity.setReportDate(request.reportDate());
    entity.setHolidayType(calculation.holidayType().getHolidayType());
    applyCalculation(entity, calculation);
    entity.setRemarks(normalizeRemarks(request.remarks()));
    dailyReportRepository.save(entity);
    replaceWorkItems(entity.getReportId(), request.workItems());
    return mapToResponse(entity, principal);
  }

  public SearchOptionsResponse getSearchOptions(AppPrincipal principal) {
    List<SearchOptionsResponse.Option> statuses = List.of(
        new SearchOptionsResponse.Option(ApprovalStatus.DRAFT.name(), "下書き"),
        new SearchOptionsResponse.Option(ApprovalStatus.PENDING.name(), "承認待ち"),
        new SearchOptionsResponse.Option(ApprovalStatus.REJECTED.name(), "差戻し"),
        new SearchOptionsResponse.Option(ApprovalStatus.APPROVED.name(), "承認済み"));
    List<HolidayTypeOption> holidayTypes = holidayTypeRepository.findAllByOrderByDisplayOrderAscHolidayTypeAsc().stream()
        .map(row -> new HolidayTypeOption(
            row.getHolidayType(),
            row.getHolidayTypeName(),
            row.getDisplayOrder(),
            row.isRequiresWorkTime(),
            row.isAllowsWorkItems(),
            row.isEnabled()))
        .toList();

    if (principal.role() == UserRole.EMPLOYEE) {
      throw new AccessDeniedException("Group and employee search options are unavailable to employees");
    }

    Set<String> targetGroups = new HashSet<>();
    if (principal.role() == UserRole.MANAGER) {
      targetGroups.addAll(authorizationService.managerGroupIds(principal));
    }

    Map<String, String> groupNameById = new HashMap<>();
    List<UserEntity> users = principal.role() == UserRole.ADMIN
        ? userRepository.findByUserRole(UserRole.EMPLOYEE)
        : userRepository.findByGroupIdIn(new ArrayList<>(targetGroups));
    users.stream()
        .sorted(Comparator.comparing(UserEntity::getUserId))
        .forEach(user -> {
          if (user.getGroupId() != null && user.getGroupName() != null) {
            groupNameById.putIfAbsent(user.getGroupId(), user.getGroupName());
          }
        });
    dailyReportRepository.findAll().stream()
        .filter(report -> principal.role() == UserRole.ADMIN || targetGroups.contains(report.getGroupId()))
        .sorted(Comparator.comparing(DailyReportEntity::getReportDate).reversed()
            .thenComparing(DailyReportEntity::getReportId))
        .forEach(report -> groupNameById.putIfAbsent(report.getGroupId(), report.getGroupName()));

    List<SearchOptionsResponse.Option> groups = groupNameById.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .map(entry -> new SearchOptionsResponse.Option(entry.getKey(), entry.getValue()))
        .toList();

    List<SearchOptionsResponse.Option> employees = users.stream()
        .sorted(Comparator.comparing(UserEntity::getEmployeeId))
        .map(user -> new SearchOptionsResponse.Option(user.getEmployeeId(), user.getUserName()))
        .toList();

    return new SearchOptionsResponse(statuses, holidayTypes, groups, employees);
  }

  private void applyCalculation(DailyReportEntity entity, ReportCalculation calculation) {
    entity.setBreakTypeId(calculation.breakTypeId());
    entity.setBreakTypeName(calculation.breakTypeName());
    entity.setWorkTimeTypeId(calculation.workTimeTypeId());
    entity.setWorkTimeTypeName(calculation.workTimeTypeName());
    entity.setStartTimeMinutes(calculation.startMinutes());
    entity.setEndTimeMinutes(calculation.endMinutes());
    entity.setBreakMinutes(calculation.breakMinutes());
    entity.setWorkMinutes(calculation.workMinutes());
    entity.setRegularWorkMinutes(calculation.regularMinutes());
    entity.setOvertimeWorkMinutes(calculation.overtimeMinutes());
    entity.setNightWorkMinutes(calculation.nightMinutes());
  }

  private void replaceWorkItems(String reportId, List<DailyReportWorkItemRequest> workItems) {
    dailyReportWorkItemRepository.deleteByReportId(reportId);
    List<DailyReportWorkItemRequest> safeItems = workItems == null ? List.of() : workItems;
    int order = 1;
    for (DailyReportWorkItemRequest request : safeItems) {
      DailyReportWorkItemEntity entity = new DailyReportWorkItemEntity();
      entity.setWorkItemId(UUID.randomUUID().toString());
      entity.setReportId(reportId);
      entity.setProjectId(request.projectId());
      entity.setWorkCategoryId(request.workCategoryId());
      entity.setWorkMinutes(request.workMinutes());
      entity.setDisplayOrder(order++);
      dailyReportWorkItemRepository.save(entity);
    }
  }

  private DailyReportResponse mapToResponse(DailyReportEntity entity, AppPrincipal principal) {
    Map<String, String> projectNames = projectRepository.findAll().stream()
        .collect(java.util.stream.Collectors.toMap(ProjectEntity::getProjectId, ProjectEntity::getProjectName));
    Map<String, String> categoryNames = workCategoryRepository.findAll().stream()
        .collect(java.util.stream.Collectors.toMap(
            WorkCategoryEntity::getWorkCategoryId, WorkCategoryEntity::getWorkCategoryName));
    List<DailyReportWorkItemResponse> items = dailyReportWorkItemRepository.findByReportIdOrderByDisplayOrderAsc(entity.getReportId())
        .stream()
        .map(item -> new DailyReportWorkItemResponse(
            item.getWorkItemId(),
            item.getProjectId(),
            projectNames.get(item.getProjectId()),
            item.getWorkCategoryId(),
            categoryNames.get(item.getWorkCategoryId()),
            item.getWorkMinutes(),
            item.getDisplayOrder()))
        .toList();
    return new DailyReportResponse(
        entity.getReportId(),
        entity.getEmployeeUserId(),
        entity.getEmployeeId(),
        entity.getEmployeeName(),
        entity.getGroupId(),
        entity.getGroupName(),
        entity.getReportDate(),
        entity.getHolidayType(),
        holidayTypeRepository.findById(entity.getHolidayType()).map(HolidayTypeEntity::getHolidayTypeName).orElse(null),
        entity.getBreakTypeId(),
        entity.getBreakTypeName(),
        entity.getWorkTimeTypeId(),
        entity.getWorkTimeTypeName(),
        TimeFormat.format(entity.getStartTimeMinutes()),
        TimeFormat.format(entity.getEndTimeMinutes()),
        entity.getStartTimeMinutes(),
        entity.getEndTimeMinutes(),
        entity.getBreakMinutes(),
        entity.getWorkMinutes(),
        entity.getRegularWorkMinutes(),
        entity.getOvertimeWorkMinutes(),
        entity.getNightWorkMinutes(),
        entity.getRemarks(),
        entity.getApprovalStatus(),
        entity.getSubmittedAt(),
        entity.getApproverUserId(),
        entity.getApproverName(),
        entity.getApprovedAt(),
        entity.getRejectorUserId(),
        entity.getRejectorName(),
        entity.getRejectedAt(),
        entity.getRejectComment(),
        isEditableByPrincipal(principal, entity),
        items);
  }

  private boolean isEditableByPrincipal(AppPrincipal principal, DailyReportEntity report) {
    return principal.role() == UserRole.EMPLOYEE
        && principal.userId().equals(report.getEmployeeUserId())
        && report.getApprovalStatus().editableByEmployee();
  }

  private void validateSearchRequest(DailyReportSearchRequest request, AppPrincipal principal) {
    List<ApiFieldError> errors = new ArrayList<>();
    if ((request.from() == null) != (request.to() == null)) {
      errors.add(new ApiFieldError("from", "from and to must be supplied together"));
      errors.add(new ApiFieldError("to", "from and to must be supplied together"));
    }
    if (request.from() != null && request.to() != null && request.from().isAfter(request.to())) {
      errors.add(new ApiFieldError("from", "from must be before or equal to to"));
    }
    if (request.from() != null && request.to() != null
        && ChronoUnit.DAYS.between(request.from(), request.to()) > 365) {
      errors.add(new ApiFieldError("to", "date range must be 366 days or less inclusive"));
    }
    if (request.month() == null && (request.from() == null || request.to() == null)) {
      errors.add(new ApiFieldError("month", "month or a complete from/to range is required"));
    }
    if (request.employeeId() != null && !request.employeeId().isBlank()) {
      UserEntity employee = userRepository.findByEmployeeId(request.employeeId()).orElse(null);
      if (employee == null || employee.getUserRole() != UserRole.EMPLOYEE) {
        throw new AccessDeniedException("employeeId is not selectable");
      }
      if (principal.role() == UserRole.MANAGER) {
        Set<String> groups = authorizationService.managerGroupIds(principal);
        boolean currentOrHistoricalAccess = groups.contains(employee.getGroupId())
            || dailyReportRepository.findAll().stream().anyMatch(report ->
                request.employeeId().equals(report.getEmployeeId()) && groups.contains(report.getGroupId()));
        if (!currentOrHistoricalAccess) {
          throw new AccessDeniedException("employeeId is out of permission scope");
        }
      }
    }
    if (request.groupId() != null && !request.groupId().isBlank() && principal.role() == UserRole.ADMIN) {
      boolean groupExists = userRepository.findAll().stream().anyMatch(user -> request.groupId().equals(user.getGroupId()))
          || dailyReportRepository.findAll().stream().anyMatch(report -> request.groupId().equals(report.getGroupId()));
      if (!groupExists) {
        throw new AccessDeniedException("groupId does not exist");
      }
    }
    if (request.holidayType() != null && holidayTypeRepository.findById(request.holidayType()).filter(HolidayTypeEntity::isEnabled).isEmpty()) {
      errors.add(new ApiFieldError("holidayType", "holidayType is unknown"));
    }
    if (principal.role() == UserRole.EMPLOYEE && request.employeeId() != null && !request.employeeId().isBlank()) {
      errors.add(new ApiFieldError("employeeId", "employeeId filter is not allowed for employee role"));
    }
    if (principal.role() == UserRole.EMPLOYEE && request.groupId() != null && !request.groupId().isBlank()) {
      errors.add(new ApiFieldError("groupId", "groupId filter is not allowed for employee role"));
    }
    if (principal.role() == UserRole.MANAGER && request.groupId() != null && !request.groupId().isBlank()) {
      if (!authorizationService.managerGroupIds(principal).contains(request.groupId())) {
        throw new AccessDeniedException("groupId is out of permission scope");
      }
    }
    if (!errors.isEmpty()) {
      throw new ApiValidationException("Request validation failed", errors);
    }
  }

  private LocalDate[] resolveDateRange(YearMonth month, LocalDate from, LocalDate to) {
    if (from != null || to != null) {
      return new LocalDate[] {from, to};
    }
    if (month != null) {
      return new LocalDate[] {month.atDay(1), month.atEndOfMonth()};
    }
    return new LocalDate[] {null, null};
  }

  private ReportCalculation validateAndCalculate(DailyReportUpsertRequest request, UserEntity employee) {
    List<ApiFieldError> errors = new ArrayList<>();
    HolidayTypeEntity holidayType = holidayTypeRepository.findById(request.holidayType()).orElse(null);
    if (holidayType == null || !holidayType.isEnabled()) {
      errors.add(new ApiFieldError("holidayType", "holidayType must be an enabled master value"));
    }
    if (request.remarks() != null && request.remarks().length() > 1000) {
      errors.add(new ApiFieldError("remarks", "remarks must be 1000 characters or less"));
    }

    Integer startMinutes = TimeFormat.parseToMinutes(request.startTime(), "startTime");
    Integer endMinutes = TimeFormat.parseToMinutes(request.endTime(), "endTime");
    List<DailyReportWorkItemRequest> workItems = request.workItems() == null ? List.of() : request.workItems();
    boolean hasAnyWorkInput = startMinutes != null || endMinutes != null || !workItems.isEmpty();

    if (holidayType != null) {
      if (holidayType.isRequiresWorkTime()) {
        if (startMinutes == null) { errors.add(new ApiFieldError("startTime", "startTime is required")); }
        if (endMinutes == null) { errors.add(new ApiFieldError("endTime", "endTime is required")); }
        if (workItems.isEmpty()) { errors.add(new ApiFieldError("workItems", "workItems must contain at least one item")); }
      } else if (!holidayType.isAllowsWorkItems() && hasAnyWorkInput) {
        errors.add(new ApiFieldError("workItems", "work items and work time are not allowed for this holidayType"));
      } else if (holidayType.isAllowsWorkItems() && hasAnyWorkInput) {
        if (startMinutes == null) { errors.add(new ApiFieldError("startTime", "startTime is required when work is recorded")); }
        if (endMinutes == null) { errors.add(new ApiFieldError("endTime", "endTime is required when work is recorded")); }
        if (workItems.isEmpty()) { errors.add(new ApiFieldError("workItems", "workItems must contain at least one item")); }
      } else if (holidayType.isAllowsWorkItems() && !hasAnyWorkInput) {
        if (!errors.isEmpty()) {
          throw new ApiValidationException("Request validation failed", errors);
        }
        return ReportCalculation.nonWorkday(holidayType);
      }
    }

    if (startMinutes != null && endMinutes != null && endMinutes <= startMinutes) {
      errors.add(new ApiFieldError("endTime", "endTime must be later than startTime"));
    }
    if (!errors.isEmpty()) {
      throw new ApiValidationException("Request validation failed", errors);
    }

    for (int i = 0; i < workItems.size(); i++) {
      DailyReportWorkItemRequest workItem = workItems.get(i);
      if (projectRepository.findById(workItem.projectId()).filter(ProjectEntity::isEnabled).isEmpty()) {
        errors.add(new ApiFieldError("workItems[" + i + "].projectId", "projectId must be an enabled master value"));
      }
      if (workCategoryRepository.findById(workItem.workCategoryId()).filter(WorkCategoryEntity::isEnabled).isEmpty()) {
        errors.add(new ApiFieldError("workItems[" + i + "].workCategoryId", "workCategoryId must be an enabled master value"));
      }
    }
    if (!errors.isEmpty()) {
      throw new ApiValidationException("Request validation failed", errors);
    }

    String breakTypeId = required(employee.getBreakTypeId(), "breakTypeId");
    BreakTypeEntity breakType = breakTypeRepository.findByBreakTypeIdAndEnabledTrue(breakTypeId)
        .orElseThrow(() -> new ApiValidationException("Request validation failed",
            List.of(new ApiFieldError("breakTypeId", "enabled break type is not configured for employee"))));
    List<BreakTypePeriodEntity> periods = breakTypePeriodRepository.findByIdBreakTypeIdOrderByIdDisplayOrderAsc(breakTypeId);
    String workTimeTypeId = required(employee.getWorkTimeTypeId(), "workTimeTypeId");
    WorkTimeTypeEntity workTimeType = workTimeTypeRepository.findByWorkTimeTypeIdAndEnabledTrue(workTimeTypeId)
        .orElseThrow(() -> new ApiValidationException("Request validation failed",
            List.of(new ApiFieldError("workTimeTypeId", "enabled work time type is not configured for employee"))));

    int breakMinutes = calculateBreakMinutes(startMinutes, endMinutes, periods);
    int totalMinutes = endMinutes - startMinutes;
    if (breakMinutes >= totalMinutes) {
      throw new ApiValidationException("Request validation failed",
          List.of(new ApiFieldError("startTime", "break time must be less than work duration")));
    }
    int workMinutes = totalMinutes - breakMinutes;
    if (workMinutes < 1) {
      throw new ApiValidationException("Request validation failed",
          List.of(new ApiFieldError("startTime", "workMinutes must be at least 1")));
    }

    WorkBreakdown breakdown = calculateBreakdown(startMinutes, endMinutes, periods, workTimeType);
    int workItemSum = workItems.stream().mapToInt(DailyReportWorkItemRequest::workMinutes).sum();
    if (workItemSum != breakdown.workMinutes()) {
      throw new ApiValidationException("Request validation failed",
          List.of(new ApiFieldError("workItems", "sum of workMinutes must match calculated work minutes")));
    }

    return new ReportCalculation(
        holidayType,
        startMinutes,
        endMinutes,
        breakMinutes,
        breakdown.workMinutes(),
        breakdown.regularMinutes(),
        breakdown.overtimeMinutes(),
        breakdown.nightMinutes(),
        breakType.getBreakTypeId(),
        breakType.getBreakTypeName(),
        workTimeType.getWorkTimeTypeId(),
        workTimeType.getWorkTimeTypeName());
  }

  private int calculateBreakMinutes(int start, int end, List<BreakTypePeriodEntity> periods) {
    int total = 0;
    for (BreakTypePeriodEntity period : periods) {
      int overlapStart = Math.max(start, period.getStartMinutes());
      int overlapEnd = Math.min(end, period.getEndMinutes());
      if (overlapEnd > overlapStart) {
        total += overlapEnd - overlapStart;
      }
    }
    return total;
  }

  private WorkBreakdown calculateBreakdown(
      int start,
      int end,
      List<BreakTypePeriodEntity> breakPeriods,
      WorkTimeTypeEntity workTimeType) {
    boolean[] breakMask = new boolean[1440];
    for (BreakTypePeriodEntity period : breakPeriods) {
      int pStart = Math.max(0, period.getStartMinutes());
      int pEnd = Math.min(1440, period.getEndMinutes());
      for (int minute = pStart; minute < pEnd; minute++) {
        breakMask[minute] = true;
      }
    }
    int regular = 0;
    int overtime = 0;
    int night = 0;
    int work = 0;
    for (int minute = start; minute < end; minute++) {
      if (breakMask[minute]) {
        continue;
      }
      work++;
      if (isNight(minute, workTimeType)) {
        night++;
      } else if (minute >= workTimeType.getRegularStartMinutes() && minute < workTimeType.getRegularEndMinutes()) {
        regular++;
      } else {
        overtime++;
      }
    }
    if (work != regular + overtime + night) {
      throw new IllegalStateException("Work breakdown calculation must be deterministic and consistent");
    }
    return new WorkBreakdown(work, regular, overtime, night);
  }

  private boolean isNight(int minute, WorkTimeTypeEntity type) {
    int nightStart = type.getNightStartMinutes();
    int nightEnd = type.getNightEndMinutes();
    if (nightStart <= nightEnd) {
      return minute >= nightStart && minute < nightEnd;
    }
    return minute >= nightStart || minute < nightEnd;
  }

  private String required(String value, String fieldName) {
    if (value == null || value.isBlank()) {
      throw new ApiValidationException(
          "Request validation failed",
          List.of(new ApiFieldError(fieldName, fieldName + " is not configured")));
    }
    return value;
  }

  private String normalizeRemarks(String remarks) {
    if (remarks == null || remarks.isBlank()) {
      return null;
    }
    return remarks;
  }

  private record WorkBreakdown(int workMinutes, int regularMinutes, int overtimeMinutes, int nightMinutes) {}

  private record ReportCalculation(
      HolidayTypeEntity holidayType,
      Integer startMinutes,
      Integer endMinutes,
      Integer breakMinutes,
      Integer workMinutes,
      Integer regularMinutes,
      Integer overtimeMinutes,
      Integer nightMinutes,
      String breakTypeId,
      String breakTypeName,
      String workTimeTypeId,
      String workTimeTypeName) {

    static ReportCalculation nonWorkday(HolidayTypeEntity holidayType) {
      return new ReportCalculation(holidayType, null, null, 0, 0, 0, 0, 0, null, null, null, null);
    }
  }
}
