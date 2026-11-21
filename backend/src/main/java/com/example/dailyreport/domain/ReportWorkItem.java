package com.example.dailyreport.domain;

public record ReportWorkItem(
        String workItemId,
        String projectId,
        String projectName,
        String workCategoryId,
        String workCategoryName,
        int workMinutes,
        int displayOrder
) {
}
