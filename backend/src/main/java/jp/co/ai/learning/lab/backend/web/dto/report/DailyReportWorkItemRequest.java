package jp.co.ai.learning.lab.backend.web.dto.report;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record DailyReportWorkItemRequest(
    @NotBlank(message = "projectId is required")
    String projectId,
    @NotBlank(message = "workCategoryId is required")
    String workCategoryId,
    @NotNull(message = "workMinutes is required")
    @Min(value = 1, message = "workMinutes must be at least 1")
    Integer workMinutes
) {
}
