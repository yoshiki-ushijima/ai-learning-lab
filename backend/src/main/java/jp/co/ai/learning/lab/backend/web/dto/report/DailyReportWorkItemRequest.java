package jp.co.ai.learning.lab.backend.web.dto.report;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 日報作業項目の要求を表します。 */
public record DailyReportWorkItemRequest(
    @NotBlank(message = "案件は必須です")
    String projectId,
    @NotBlank(message = "作業分類は必須です")
    String workCategoryId,
    @NotNull(message = "作業時間は必須です")
    @Min(value = 1, message = "作業時間は1分以上にしてください")
    Integer workMinutes
) {
}
