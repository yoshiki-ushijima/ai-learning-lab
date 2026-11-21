package com.example.dailyreport.domain;

public record ReportItemSaveData(
        String workItemId,
        String reportId,
        String projectId,
        String workCategoryId,
        int workMinutes,
        int displayOrder
) {
}
