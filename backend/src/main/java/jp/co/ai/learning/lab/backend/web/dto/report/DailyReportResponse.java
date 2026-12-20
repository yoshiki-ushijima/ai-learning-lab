package jp.co.ai.learning.lab.backend.web.dto.report;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;

/** 日報詳細のレスポンスを表します。 */
public record DailyReportResponse(
    String reportId,
    String employeeUserId,
    String employeeId,
    String employeeName,
    String groupId,
    String groupName,
    LocalDate reportDate,
    String holidayType,
    String holidayTypeName,
    String breakTypeId,
    String breakTypeName,
    String workTimeTypeId,
    String workTimeTypeName,
    String startTime,
    String endTime,
    Integer startTimeMinutes,
    Integer endTimeMinutes,
    Integer breakMinutes,
    Integer workMinutes,
    Integer regularWorkMinutes,
    Integer overtimeWorkMinutes,
    Integer nightWorkMinutes,
    String remarks,
    ApprovalStatus approvalStatus,
    OffsetDateTime submittedAt,
    String approverUserId,
    String approverName,
    OffsetDateTime approvedAt,
    String rejectorUserId,
    String rejectorName,
    OffsetDateTime rejectedAt,
    String rejectComment,
    boolean editable,
    List<DailyReportWorkItemResponse> workItems
) {
}
