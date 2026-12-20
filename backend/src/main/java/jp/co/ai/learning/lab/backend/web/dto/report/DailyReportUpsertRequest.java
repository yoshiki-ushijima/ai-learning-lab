package jp.co.ai.learning.lab.backend.web.dto.report;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record DailyReportUpsertRequest(
    @NotNull(message = "reportDate is required")
    LocalDate reportDate,
    @NotBlank(message = "holidayType is required")
    String holidayType,
    String startTime,
    String endTime,
    String remarks,
    @Valid
    List<DailyReportWorkItemRequest> workItems
) {
}
