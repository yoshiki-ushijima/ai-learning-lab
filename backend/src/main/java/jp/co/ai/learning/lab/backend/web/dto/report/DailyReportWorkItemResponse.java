package jp.co.ai.learning.lab.backend.web.dto.report;

public record DailyReportWorkItemResponse(
    String workItemId,
    String projectId,
    String workCategoryId,
    Integer workMinutes,
    Integer displayOrder
) {
}
