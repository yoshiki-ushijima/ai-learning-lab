package com.example.dailyreport.service;

import com.example.dailyreport.api.ApiDtos.ReportDetailResponse;
import com.example.dailyreport.api.ApiDtos.ReportItemRequest;
import com.example.dailyreport.api.ApiDtos.ReportRequest;
import com.example.dailyreport.api.ApiDtos.ReportSummaryResponse;
import com.example.dailyreport.api.ApiDtos.ReportWorkItemResponse;
import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.ApprovalStatus;
import com.example.dailyreport.domain.BreakType;
import com.example.dailyreport.domain.HolidayType;
import com.example.dailyreport.domain.HolidayTypeCode;
import com.example.dailyreport.domain.ReportData;
import com.example.dailyreport.domain.ReportItemSaveData;
import com.example.dailyreport.domain.ReportSaveData;
import com.example.dailyreport.domain.ReportTimeCalculation;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.domain.WorkTimeType;
import com.example.dailyreport.exception.ApiException;
import com.example.dailyreport.exception.ApiExceptions;
import com.example.dailyreport.repository.ManagerGroupPermissionRepository;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.ReportRepository;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.security.CurrentUserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ReportService {

    private static final Set<String> SEARCH_PARAMETERS = Set.of(
            "month",
            "from",
            "to",
            "employeeId",
            "groupId",
            "approvalStatus",
            "holidayType"
    );
    private static final DateTimeFormatter MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("uuuu-MM");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Tokyo");

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final ManagerGroupPermissionRepository managerGroupPermissionRepository;
    private final MasterRepository masterRepository;
    private final ReportRepository reportRepository;
    private final TimeCalculationService timeCalculationService;
    private final Clock clock;

    public ReportService(
            CurrentUserService currentUserService,
            UserRepository userRepository,
            ManagerGroupPermissionRepository managerGroupPermissionRepository,
            MasterRepository masterRepository,
            ReportRepository reportRepository,
            TimeCalculationService timeCalculationService
    ) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.managerGroupPermissionRepository = managerGroupPermissionRepository;
        this.masterRepository = masterRepository;
        this.reportRepository = reportRepository;
        this.timeCalculationService = timeCalculationService;
        this.clock = Clock.system(BUSINESS_ZONE);
    }

    @Transactional(readOnly = true)
    public List<ReportSummaryResponse> search(Map<String, String[]> rawParameters) {
        AppUser user = currentUserService.requireCurrentUser();
        Map<String, String> parameters = validateSearchParameterShape(rawParameters);
        ReportPeriod period = parsePeriod(parameters);
        ApprovalStatus approvalStatus = parseApprovalStatus(parameters.get("approvalStatus"));
        String holidayType = validateHolidayFilter(parameters.get("holidayType"));
        String employeeId = validateOptionalIdentifier(parameters, "employeeId");
        String groupId = validateOptionalIdentifier(parameters, "groupId");
        validateFilterAccess(user, employeeId, groupId);

        return reportRepository.search(new ReportRepository.SearchCriteria(
                user.role(),
                user.userId(),
                period.from(),
                period.to(),
                employeeId,
                groupId,
                approvalStatus,
                holidayType
        )).stream()
                .map(report -> toSummary(report, user))
                .toList();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReportDetailResponse getDetail(String reportId) {
        AppUser user = currentUserService.requireCurrentUser();
        ReportData report = reportRepository.findById(reportId, false)
                .orElseThrow(() -> ApiExceptions.notFound("指定された日報が見つかりません。"));
        requireReadAccess(user, report);
        return toDetail(report, user);
    }

    @Transactional
    public ReportDetailResponse create(ReportRequest request) {
        AppUser employee = currentUserService.requireRole(UserRole.EMPLOYEE);
        requireEmployeeSaveConfiguration(employee);
        if (reportRepository.existsForEmployeeAndDate(
                employee.userId(), parseDate(request.reportDate()), null
        )) {
            throw duplicateDate();
        }
        PreparedReport prepared = prepareReport(employee, request);
        ReportSaveData report = new ReportSaveData(
                UUID.randomUUID().toString(),
                employee.userId(),
                employee.employeeId(),
                employee.employeeName(),
                employee.groupId(),
                employee.groupName(),
                prepared.reportDate(),
                prepared.holidayType().code(),
                prepared.breakTypeId(),
                prepared.breakTypeName(),
                prepared.workTimeTypeId(),
                prepared.workTimeTypeName(),
                prepared.startTimeMinutes(),
                prepared.endTimeMinutes(),
                prepared.breakMinutes(),
                prepared.workMinutes(),
                prepared.regularWorkMinutes(),
                prepared.overtimeWorkMinutes(),
                prepared.nightWorkMinutes(),
                request.remarks(),
                ApprovalStatus.DRAFT
        );
        try {
            reportRepository.insert(report);
            reportRepository.replaceWorkItems(
                    report.reportId(),
                    toSavedItems(report.reportId(), request.workItems())
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicateDate();
        }
        return getDetailInCurrentTransaction(report.reportId(), employee);
    }

    @Transactional
    public ReportDetailResponse update(String reportId, ReportRequest request) {
        AppUser employee = currentUserService.requireRole(UserRole.EMPLOYEE);
        ReportData existing = reportRepository.findById(reportId, true)
                .orElseThrow(() -> ApiExceptions.notFound("指定された日報が見つかりません。"));
        if (!existing.employeeUserId().equals(employee.userId())) {
            throw ApiExceptions.forbidden("この日報を編集する権限がありません。");
        }
        if (existing.approvalStatus() != ApprovalStatus.DRAFT
                && existing.approvalStatus() != ApprovalStatus.REJECTED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "REPORT_NOT_EDITABLE",
                    "承認待ち・承認済みの日報は編集できません。"
            );
        }

        requireEmployeeSaveConfiguration(employee);
        if (reportRepository.existsForEmployeeAndDate(
                employee.userId(), parseDate(request.reportDate()), reportId
        )) {
            throw duplicateDate();
        }
        PreparedReport prepared = prepareReport(employee, request);
        ReportSaveData report = new ReportSaveData(
                existing.reportId(),
                existing.employeeUserId(),
                existing.employeeId(),
                existing.employeeName(),
                existing.groupId(),
                existing.groupName(),
                prepared.reportDate(),
                prepared.holidayType().code(),
                prepared.breakTypeId(),
                prepared.breakTypeName(),
                prepared.workTimeTypeId(),
                prepared.workTimeTypeName(),
                prepared.startTimeMinutes(),
                prepared.endTimeMinutes(),
                prepared.breakMinutes(),
                prepared.workMinutes(),
                prepared.regularWorkMinutes(),
                prepared.overtimeWorkMinutes(),
                prepared.nightWorkMinutes(),
                request.remarks(),
                existing.approvalStatus()
        );
        try {
            reportRepository.update(report);
            reportRepository.replaceWorkItems(
                    report.reportId(),
                    toSavedItems(report.reportId(), request.workItems())
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicateDate();
        }
        return getDetailInCurrentTransaction(report.reportId(), employee);
    }

    private PreparedReport prepareReport(AppUser employee, ReportRequest request) {
        LocalDate reportDate = parseDate(request.reportDate());
        HolidayType holidayType = masterRepository.findHolidayType(request.holidayType())
                .filter(HolidayType::enabled)
                .orElseThrow(() -> ApiExceptions.badRequest(
                        "休日区分が不正です。",
                        Map.of("holidayType", "有効な休日区分を選択してください。")
                ));
        try {
            HolidayTypeCode.valueOf(holidayType.code());
        } catch (IllegalArgumentException exception) {
            throw ApiExceptions.badRequest(
                    "休日区分が不正です。",
                    Map.of("holidayType", "定義済みの休日区分を選択してください。")
            );
        }

        List<ReportItemRequest> items = request.workItems();
        boolean hasStart = request.startTime() != null;
        boolean hasEnd = request.endTime() != null;
        boolean hasItems = !items.isEmpty();

        if (!holidayType.allowsWorkItems() && hasItems) {
            throw ApiExceptions.badRequest(
                    "作業明細を登録できない休日区分です。",
                    Map.of("workItems", "この休日区分では作業明細を登録できません。")
            );
        }
        if (!hasStart && !hasEnd && !hasItems && !holidayType.requiresWorkTime()) {
            return new PreparedReport(
                    reportDate, holidayType,
                    null, null,
                    null, null,
                    null, null,
                    null, null,
                    null, null,
                    null
            );
        }

        Map<String, String> missingTimes = new LinkedHashMap<>();
        if (!hasStart) {
            missingTimes.put("startTime", "勤務開始時刻を入力してください。");
        }
        if (!hasEnd) {
            missingTimes.put("endTime", "勤務終了時刻を入力してください。");
        }
        if (!missingTimes.isEmpty()) {
            throw ApiExceptions.badRequest("勤務時刻が不正です。", missingTimes);
        }

        int startMinutes = parseTime(request.startTime(), "startTime");
        int endMinutes = parseTime(request.endTime(), "endTime");
        if (endMinutes <= startMinutes) {
            throw ApiExceptions.badRequest(
                    "勤務時刻が不正です。",
                    Map.of("endTime", "勤務終了時刻は勤務開始時刻より後にしてください。")
            );
        }
        if (items.isEmpty()) {
            throw ApiExceptions.badRequest(
                    "作業明細が必要です。",
                    Map.of("workItems", "作業明細を1件以上入力してください。")
            );
        }

        BreakType breakType = masterRepository.findBreakType(employee.breakTypeId())
                .filter(BreakType::enabled)
                .orElseThrow(() -> ApiExceptions.badRequest(
                        "社員の休憩区分が不正です。",
                        Map.of("breakType", "社員に有効な休憩区分を設定してください。")
                ));
        WorkTimeType workTimeType = masterRepository.findWorkTimeType(employee.workTimeTypeId())
                .filter(WorkTimeType::enabled)
                .orElseThrow(() -> ApiExceptions.badRequest(
                        "社員の勤務区分が不正です。",
                        Map.of("workTimeType", "社員に有効な勤務区分を設定してください。")
                ));
        ReportTimeCalculation calculation = timeCalculationService.calculate(
                startMinutes,
                endMinutes,
                breakType,
                workTimeType
        );
        if (calculation.breakMinutes() >= endMinutes - startMinutes
                || calculation.workMinutes() < 1) {
            throw ApiExceptions.badRequest(
                    "勤務時間が不正です。",
                    Map.of("startTime", "自動算出休憩時間を除いた実勤務時間は1分以上必要です。")
            );
        }

        validateWorkItems(items);
        long itemMinutes = items.stream()
                .mapToLong(ReportItemRequest::workMinutes)
                .sum();
        if (itemMinutes != calculation.workMinutes()) {
            throw ApiExceptions.badRequest(
                    "作業時間合計が実勤務時間と一致していません。",
                    Map.of(
                            "workItems",
                            "作業時間合計を実勤務時間（"
                                    + calculation.workMinutes()
                                    + "分）と一致させてください。"
                    )
            );
        }
        return new PreparedReport(
                reportDate,
                holidayType,
                breakType.id(),
                breakType.name(),
                workTimeType.id(),
                workTimeType.name(),
                startMinutes,
                endMinutes,
                calculation.breakMinutes(),
                calculation.workMinutes(),
                calculation.regularWorkMinutes(),
                calculation.overtimeWorkMinutes(),
                calculation.nightWorkMinutes()
        );
    }

    private void validateWorkItems(List<ReportItemRequest> items) {
        Set<String> projects = new HashSet<>();
        Set<String> categories = new HashSet<>();
        masterRepository.findEnabledProjects().forEach(project -> projects.add(project.id()));
        masterRepository.findEnabledWorkCategories()
                .forEach(category -> categories.add(category.id()));
        Map<String, String> errors = new LinkedHashMap<>();
        for (int index = 0; index < items.size(); index++) {
            ReportItemRequest item = items.get(index);
            String projectField = "workItems[" + index + "].projectId";
            String categoryField = "workItems[" + index + "].workCategoryId";
            if (!projects.contains(item.projectId())) {
                errors.put(projectField, "有効な案件を選択してください。");
            }
            if (!categories.contains(item.workCategoryId())) {
                errors.put(categoryField, "有効な作業分類を選択してください。");
            }
        }
        if (!errors.isEmpty()) {
            throw ApiExceptions.badRequest("作業明細が不正です。", errors);
        }
    }

    private ReportPeriod parsePeriod(Map<String, String> parameters) {
        String month = parameters.get("month");
        String from = parameters.get("from");
        String to = parameters.get("to");
        if (month != null && (from != null || to != null)) {
            throw ApiExceptions.badRequest(
                    "検索期間の指定が重複しています。",
                    Map.of("month", "対象年月と日付範囲は同時に指定できません。")
            );
        }
        if ((from == null) != (to == null)) {
            throw ApiExceptions.badRequest(
                    "日付範囲が不正です。",
                    Map.of("from", "開始日と終了日は両方指定してください。")
            );
        }
        if (month != null) {
            try {
                YearMonth yearMonth = YearMonth.parse(month, MONTH_FORMATTER);
                return new ReportPeriod(yearMonth.atDay(1), yearMonth.atEndOfMonth());
            } catch (DateTimeParseException exception) {
                throw ApiExceptions.badRequest(
                        "対象年月が不正です。",
                        Map.of("month", "対象年月はyyyy-MM形式で入力してください。")
                );
            }
        }
        if (from != null) {
            LocalDate fromDate = parseSearchDate(from, "from");
            LocalDate toDate = parseSearchDate(to, "to");
            if (toDate.isBefore(fromDate)) {
                throw ApiExceptions.badRequest(
                        "日付範囲が不正です。",
                        Map.of("to", "終了日は開始日以降を入力してください。")
                );
            }
            long inclusiveDays = ChronoUnit.DAYS.between(fromDate, toDate) + 1;
            if (inclusiveDays > 366) {
                throw ApiExceptions.badRequest(
                        "日付範囲が不正です。",
                        Map.of("from", "開始日と終了日の範囲は366日以内にしてください。")
                );
            }
            return new ReportPeriod(fromDate, toDate);
        }
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);
        return new ReportPeriod(current.atDay(1), current.atEndOfMonth());
    }

    private void validateFilterAccess(AppUser user, String employeeId, String groupId) {
        if (user.role() == UserRole.EMPLOYEE) {
            if (groupId != null) {
                throw ApiExceptions.forbidden("グループを指定する権限がありません。");
            }
            if (employeeId != null && !user.employeeId().equals(employeeId)) {
                throw ApiExceptions.forbidden("社員条件を指定する権限がありません。");
            }
            return;
        }

        List<String> permittedGroups = user.role() == UserRole.MANAGER
                ? managerGroupPermissionRepository.findGroupIds(user.userId())
                : List.of();
        if (groupId != null) {
            boolean allowedGroup = user.role() == UserRole.ADMIN
                    ? reportRepository.groupIdExists(groupId)
                    : permittedGroups.contains(groupId);
            if (!allowedGroup) {
                throw ApiExceptions.forbidden("グループを指定する権限がありません。");
            }
        }
        if (employeeId != null) {
            AppUser employee = userRepository.findEmployeeByEmployeeId(employeeId)
                    .orElseThrow(() -> ApiExceptions.forbidden("社員条件を指定する権限がありません。"));
            if (user.role() == UserRole.MANAGER
                    && (employee.groupId() == null
                    || !permittedGroups.contains(employee.groupId()))) {
                throw ApiExceptions.forbidden("社員条件を指定する権限がありません。");
            }
        }
    }

    private void requireReadAccess(AppUser user, ReportData report) {
        boolean allowed = switch (user.role()) {
            case EMPLOYEE -> report.employeeUserId().equals(user.userId());
            case MANAGER -> managerGroupPermissionRepository.findGroupIds(user.userId())
                    .contains(report.groupId());
            case ADMIN -> true;
        };
        if (!allowed) {
            throw ApiExceptions.forbidden("この日報を参照する権限がありません。");
        }
    }

    private Map<String, String> validateSearchParameterShape(Map<String, String[]> rawParameters) {
        Map<String, String> parameters = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> entry : rawParameters.entrySet()) {
            if (!SEARCH_PARAMETERS.contains(entry.getKey())) {
                throw ApiExceptions.badRequest(
                        "検索条件が不正です。",
                        Map.of(entry.getKey(), "未定義の検索条件です。")
                );
            }
            if (entry.getValue() == null || entry.getValue().length != 1) {
                throw ApiExceptions.badRequest(
                        "検索条件が重複しています。",
                        Map.of(entry.getKey(), "同じ検索条件は1回だけ指定してください。")
                );
            }
            String value = entry.getValue()[0];
            if (value == null || value.isEmpty()) {
                throw ApiExceptions.badRequest(
                        "検索条件が不正です。",
                        Map.of(entry.getKey(), "空の検索条件は指定できません。")
                );
            }
            parameters.put(entry.getKey(), value);
        }
        return parameters;
    }

    private String validateOptionalIdentifier(Map<String, String> parameters, String name) {
        String value = parameters.get(name);
        if (value != null && value.length() > 20) {
            throw ApiExceptions.badRequest(
                    "検索条件が不正です。",
                    Map.of(name, name + "は20文字以内で入力してください。")
            );
        }
        return value;
    }

    private ApprovalStatus parseApprovalStatus(String value) {
        if (value == null) {
            return null;
        }
        try {
            return ApprovalStatus.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw ApiExceptions.badRequest(
                    "承認状態が不正です。",
                    Map.of("approvalStatus", "定義済みの承認状態を選択してください。")
            );
        }
    }

    private String validateHolidayFilter(String value) {
        if (value == null) {
            return null;
        }
        masterRepository.findHolidayType(value)
                .orElseThrow(() -> ApiExceptions.badRequest(
                        "休日区分が不正です。",
                        Map.of("holidayType", "定義済みの休日区分を選択してください。")
                ));
        try {
            HolidayTypeCode.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw ApiExceptions.badRequest(
                    "休日区分が不正です。",
                    Map.of("holidayType", "定義済みの休日区分を選択してください。")
            );
        }
        return value;
    }

    private void requireEmployeeSaveConfiguration(AppUser employee) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (employee.groupId() == null || employee.groupName() == null) {
            errors.put("group", "社員の所属グループを設定してください。");
        }
        if (employee.breakTypeId() == null) {
            errors.put("breakType", "社員の休憩区分を設定してください。");
        }
        if (employee.workTimeTypeId() == null) {
            errors.put("workTimeType", "社員の勤務区分を設定してください。");
        }
        if (!errors.isEmpty()) {
            throw ApiExceptions.badRequest("社員設定が不正です。", errors);
        }
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException exception) {
            throw ApiExceptions.badRequest(
                    "日付が不正です。",
                    Map.of("reportDate", "日付はyyyy-MM-dd形式で入力してください。")
            );
        }
    }

    private LocalDate parseSearchDate(String value, String field) {
        try {
            return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException exception) {
            throw ApiExceptions.badRequest(
                    "日付範囲が不正です。",
                    Map.of(field, "日付はyyyy-MM-dd形式で入力してください。")
            );
        }
    }

    private int parseTime(String value, String field) {
        String[] components = value.split(":");
        try {
            int hour = Integer.parseInt(components[0]);
            int minute = Integer.parseInt(components[1]);
            return hour * 60 + minute;
        } catch (RuntimeException exception) {
            throw ApiExceptions.badRequest(
                    "勤務時刻が不正です。",
                    Map.of(field, "勤務時刻はHH:mm形式で入力してください。")
            );
        }
    }

    private List<ReportItemSaveData> toSavedItems(
            String reportId,
            List<ReportItemRequest> items
    ) {
        List<ReportItemSaveData> saved = new ArrayList<>();
        for (int index = 0; index < items.size(); index++) {
            ReportItemRequest item = items.get(index);
            saved.add(new ReportItemSaveData(
                    UUID.randomUUID().toString(),
                    reportId,
                    item.projectId(),
                    item.workCategoryId(),
                    item.workMinutes(),
                    index + 1
            ));
        }
        return saved;
    }

    private ApiException duplicateDate() {
        return new ApiException(
                HttpStatus.CONFLICT,
                "DUPLICATE_REPORT_DATE",
                "同じ社員・同じ日付の日報は既に登録されています。",
                Map.of("reportDate", "この日付の日報は既に登録されています。")
        );
    }

    private ReportDetailResponse getDetailInCurrentTransaction(String reportId, AppUser user) {
        ReportData report = reportRepository.findById(reportId, false)
                .orElseThrow(() -> new IllegalStateException("Saved report could not be reloaded"));
        return toDetail(report, user);
    }

    private ReportSummaryResponse toSummary(ReportData report, AppUser user) {
        return new ReportSummaryResponse(
                report.reportId(),
                report.employeeUserId(),
                report.employeeId(),
                report.employeeName(),
                report.groupId(),
                report.groupName(),
                report.reportDate(),
                report.holidayType(),
                report.holidayTypeName(),
                formatTime(report.startTimeMinutes()),
                formatTime(report.endTimeMinutes()),
                report.breakTypeId(),
                report.breakTypeName(),
                report.workTimeTypeId(),
                report.workTimeTypeName(),
                report.breakMinutes(),
                report.workMinutes(),
                report.regularWorkMinutes(),
                report.overtimeWorkMinutes(),
                report.nightWorkMinutes(),
                report.workItemMinutesTotal(),
                report.approvalStatus().name(),
                report.submittedAt(),
                report.approverUserId(),
                report.approverName(),
                report.approvedAt(),
                report.rejectorUserId(),
                report.rejectorName(),
                report.rejectedAt(),
                report.rejectComment(),
                canEdit(user, report)
        );
    }

    private ReportDetailResponse toDetail(ReportData report, AppUser user) {
        List<ReportWorkItemResponse> items = reportRepository.findWorkItems(report.reportId()).stream()
                .map(item -> new ReportWorkItemResponse(
                        item.workItemId(),
                        item.projectId(),
                        item.projectName(),
                        item.workCategoryId(),
                        item.workCategoryName(),
                        item.workMinutes(),
                        item.displayOrder()
                ))
                .toList();
        return new ReportDetailResponse(
                report.reportId(),
                report.employeeUserId(),
                report.employeeId(),
                report.employeeName(),
                report.groupId(),
                report.groupName(),
                report.reportDate(),
                report.holidayType(),
                report.holidayTypeName(),
                formatTime(report.startTimeMinutes()),
                formatTime(report.endTimeMinutes()),
                report.breakTypeId(),
                report.breakTypeName(),
                report.workTimeTypeId(),
                report.workTimeTypeName(),
                report.breakMinutes(),
                report.workMinutes(),
                report.regularWorkMinutes(),
                report.overtimeWorkMinutes(),
                report.nightWorkMinutes(),
                report.workItemMinutesTotal(),
                report.remarks(),
                report.approvalStatus().name(),
                report.submittedAt(),
                report.approverUserId(),
                report.approverName(),
                report.approvedAt(),
                report.rejectorUserId(),
                report.rejectorName(),
                report.rejectedAt(),
                report.rejectComment(),
                canEdit(user, report),
                items
        );
    }

    private boolean canEdit(AppUser user, ReportData report) {
        return user.role() == UserRole.EMPLOYEE
                && report.employeeUserId().equals(user.userId())
                && (report.approvalStatus() == ApprovalStatus.DRAFT
                || report.approvalStatus() == ApprovalStatus.REJECTED);
    }

    private String formatTime(Integer minutes) {
        if (minutes == null) {
            return null;
        }
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private record ReportPeriod(LocalDate from, LocalDate to) {
    }

    private record PreparedReport(
            LocalDate reportDate,
            HolidayType holidayType,
            String breakTypeId,
            String breakTypeName,
            String workTimeTypeId,
            String workTimeTypeName,
            Integer startTimeMinutes,
            Integer endTimeMinutes,
            Integer breakMinutes,
            Integer workMinutes,
            Integer regularWorkMinutes,
            Integer overtimeWorkMinutes,
            Integer nightWorkMinutes
    ) {
    }
}
