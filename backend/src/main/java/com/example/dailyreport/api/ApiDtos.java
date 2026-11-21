package com.example.dailyreport.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class ApiDtos {

    private ApiDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "ログインIDを入力してください。")
            @Size(max = 80, message = "ログインIDは80文字以内で入力してください。")
            @Pattern(
                    regexp = "[A-Za-z0-9_.-]+",
                    message = "ログインIDが不正です。"
            )
            String loginId,
            @NotNull(message = "パスワードを入力してください。")
            String password
    ) {
    }

    public record CsrfResponse(String token, String headerName, String parameterName) {
    }

    public record CurrentUserResponse(
            String userId,
            String employeeId,
            String userName,
            String role,
            String groupId,
            String groupName,
            String breakTypeId,
            String breakTypeName,
            String workTimeTypeId,
            String workTimeTypeName
    ) {
    }

    public record CreateUserRequest(
            @NotBlank(message = "社員IDを入力してください。")
            @Size(max = 20, message = "社員IDは20文字以内で入力してください。")
            @Pattern(
                    regexp = "[A-Za-z0-9_.-]+",
                    message = "社員IDが不正です。"
            )
            String employeeId,
            @NotBlank(message = "ログインIDを入力してください。")
            @Size(max = 80, message = "ログインIDは80文字以内で入力してください。")
            @Pattern(
                    regexp = "[A-Za-z0-9_.-]+",
                    message = "ログインIDが不正です。"
            )
            String loginId,
            @NotBlank(message = "利用者名を入力してください。")
            @Size(max = 120, message = "利用者名は120文字以内で入力してください。")
            String userName,
            @NotBlank(message = "ロールを選択してください。")
            @Pattern(
                    regexp = "EMPLOYEE|MANAGER|ADMIN",
                    message = "ロールが不正です。"
            )
            String role,
            @NotNull(message = "初期パスワードを入力してください。")
            String password,
            @Size(max = 20, message = "グループIDは20文字以内で入力してください。")
            String groupId,
            @Size(max = 120, message = "グループ名は120文字以内で入力してください。")
            String groupName,
            @Size(max = 20, message = "休憩区分IDは20文字以内で入力してください。")
            String breakTypeId,
            @Size(max = 20, message = "勤務区分IDは20文字以内で入力してください。")
            String workTimeTypeId,
            @Size(max = 50, message = "閲覧対象グループは50件以内で選択してください。")
            List<@NotBlank(message = "閲覧対象グループが不正です。")
                    @Size(max = 20, message = "グループIDは20文字以内です。")
                    String> managerGroupIds
    ) {
    }

    public record ManagedUserResponse(
            String userId,
            String employeeId,
            String loginId,
            String userName,
            String role,
            String groupId,
            String groupName,
            String breakTypeId,
            String breakTypeName,
            String workTimeTypeId,
            String workTimeTypeName,
            List<String> managerGroupIds,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    public record MasterOptionResponse(String id, String name, int displayOrder, boolean enabled) {
    }

    public record HolidayTypeResponse(
            String id,
            String code,
            String name,
            boolean requiresWorkTime,
            boolean allowsWorkItems,
            int displayOrder,
            boolean enabled
    ) {
    }

    public record BreakPeriodResponse(int startMinutes, int endMinutes) {
    }

    public record BreakTypeResponse(
            String id,
            String name,
            int displayOrder,
            boolean enabled,
            List<BreakPeriodResponse> periods
    ) {
    }

    public record WorkTimeTypeResponse(
            String id,
            String name,
            int regularStartMinutes,
            int regularEndMinutes,
            int nightStartMinutes,
            int nightEndMinutes,
            int displayOrder,
            boolean enabled
    ) {
    }

    public record GroupOptionResponse(String id, String name) {
    }

    public record EmployeeOptionResponse(
            String userId,
            String employeeId,
            String name,
            String groupId,
            String groupName
    ) {
    }

    public record MasterDataResponse(
            List<MasterOptionResponse> projects,
            List<MasterOptionResponse> workCategories,
            List<HolidayTypeResponse> holidayTypes,
            List<BreakTypeResponse> breakTypes,
            List<WorkTimeTypeResponse> workTimeTypes,
            List<GroupOptionResponse> groups,
            List<EmployeeOptionResponse> employees
    ) {
    }

    public record ReportItemRequest(
            @NotBlank(message = "案件を選択してください。")
            @Size(max = 20, message = "案件IDは20文字以内で入力してください。")
            String projectId,
            @NotBlank(message = "作業分類を選択してください。")
            @Size(max = 20, message = "作業分類IDは20文字以内で入力してください。")
            String workCategoryId,
            @NotNull(message = "作業時間を入力してください。")
            @Min(value = 1, message = "作業時間は1分以上で入力してください。")
            Integer workMinutes
    ) {
    }

    public record ReportRequest(
            @NotBlank(message = "日付を入力してください。")
            @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "日付はyyyy-MM-dd形式で入力してください。")
            String reportDate,
            @NotBlank(message = "休日区分を選択してください。")
            @Size(max = 20, message = "休日区分は20文字以内で入力してください。")
            String holidayType,
            @Pattern(
                    regexp = "([01]\\d|2[0-3]):[0-5]\\d",
                    message = "勤務開始時刻はHH:mm形式で入力してください。"
            )
            String startTime,
            @Pattern(
                    regexp = "([01]\\d|2[0-3]):[0-5]\\d",
                    message = "勤務終了時刻はHH:mm形式で入力してください。"
            )
            String endTime,
            @Size(max = 1000, message = "備考は1000文字以内で入力してください。")
            String remarks,
            @NotNull(message = "作業明細を入力してください。")
            List<@Valid ReportItemRequest> workItems
    ) {
    }

    public record ReportWorkItemResponse(
            String workItemId,
            String projectId,
            String projectName,
            String workCategoryId,
            String workCategoryName,
            int workMinutes,
            int displayOrder
    ) {
    }

    public record ReportSummaryResponse(
            String reportId,
            String employeeUserId,
            String employeeId,
            String employeeName,
            String groupId,
            String groupName,
            LocalDate reportDate,
            String holidayType,
            String holidayTypeName,
            String startTime,
            String endTime,
            String breakTypeId,
            String breakTypeName,
            String workTimeTypeId,
            String workTimeTypeName,
            Integer breakMinutes,
            Integer workMinutes,
            Integer regularWorkMinutes,
            Integer overtimeWorkMinutes,
            Integer nightWorkMinutes,
            int totalWorkItemMinutes,
            String approvalStatus,
            OffsetDateTime submittedAt,
            String approverUserId,
            String approverName,
            OffsetDateTime approvedAt,
            String rejectorUserId,
            String rejectorName,
            OffsetDateTime rejectedAt,
            String rejectComment,
            boolean canEdit
    ) {
    }

    public record ReportDetailResponse(
            String reportId,
            String employeeUserId,
            String employeeId,
            String employeeName,
            String groupId,
            String groupName,
            LocalDate reportDate,
            String holidayType,
            String holidayTypeName,
            String startTime,
            String endTime,
            String breakTypeId,
            String breakTypeName,
            String workTimeTypeId,
            String workTimeTypeName,
            Integer breakMinutes,
            Integer workMinutes,
            Integer regularWorkMinutes,
            Integer overtimeWorkMinutes,
            Integer nightWorkMinutes,
            int totalWorkItemMinutes,
            String remarks,
            String approvalStatus,
            OffsetDateTime submittedAt,
            String approverUserId,
            String approverName,
            OffsetDateTime approvedAt,
            String rejectorUserId,
            String rejectorName,
            OffsetDateTime rejectedAt,
            String rejectComment,
            boolean canEdit,
            List<ReportWorkItemResponse> workItems
    ) {
    }
}
