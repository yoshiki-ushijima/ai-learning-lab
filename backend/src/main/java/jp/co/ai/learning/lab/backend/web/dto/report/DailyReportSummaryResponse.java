package jp.co.ai.learning.lab.backend.web.dto.report;

import java.time.LocalDate;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;

/** 日報一覧項目を表します。 */
public record DailyReportSummaryResponse(
    String reportId,
    String employeeUserId,
    String employeeId,
    String employeeName,
    String groupId,
    String groupName,
    LocalDate reportDate,
    String holidayType,
    Integer workMinutes,
    ApprovalStatus approvalStatus,
    boolean editable
) {
}
