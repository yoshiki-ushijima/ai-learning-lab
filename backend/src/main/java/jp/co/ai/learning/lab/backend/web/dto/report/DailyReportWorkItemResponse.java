package jp.co.ai.learning.lab.backend.web.dto.report;

public record DailyReportWorkItemResponse(
    String workItemId,
    String projectId,
    String projectName,
    String workCategoryId,
    String workCategoryName,
    Integer workMinutes,
    Integer displayOrder
) {
}
