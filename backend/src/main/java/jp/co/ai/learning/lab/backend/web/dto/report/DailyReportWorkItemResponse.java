package jp.co.ai.learning.lab.backend.web.dto.report;

/** 日報作業項目のレスポンスを表します。 */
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
