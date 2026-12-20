package jp.co.ai.learning.lab.backend.web.dto.report;

import java.time.LocalDate;
import java.time.YearMonth;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;

public record DailyReportSearchRequest(
    YearMonth month,
    LocalDate from,
    LocalDate to,
    String employeeId,
    String groupId,
    ApprovalStatus status,
    String holidayType
) {
}
