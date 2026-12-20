package jp.co.ai.learning.lab.backend.web.dto.report;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

/** 日報登録・更新要求を表します。 */
public record DailyReportUpsertRequest(
    @NotNull(message = "日付は必須です")
    LocalDate reportDate,
    @NotBlank(message = "休日区分は必須です")
    String holidayType,
    String startTime,
    String endTime,
    String remarks,
    @Valid
    List<DailyReportWorkItemRequest> workItems
) {
}
