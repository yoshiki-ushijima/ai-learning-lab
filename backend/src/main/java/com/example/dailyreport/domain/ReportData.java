package com.example.dailyreport.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record ReportData(
        String reportId,
        String employeeUserId,
        String employeeId,
        String employeeName,
        String groupId,
        String groupName,
        LocalDate reportDate,
        String holidayType,
        String holidayTypeName,
        String breakTypeId,
        String breakTypeName,
        String workTimeTypeId,
        String workTimeTypeName,
        Integer startTimeMinutes,
        Integer endTimeMinutes,
        Integer breakMinutes,
        Integer workMinutes,
        Integer regularWorkMinutes,
        Integer overtimeWorkMinutes,
        Integer nightWorkMinutes,
        String remarks,
        ApprovalStatus approvalStatus,
        OffsetDateTime submittedAt,
        String approverUserId,
        String approverName,
        OffsetDateTime approvedAt,
        String rejectorUserId,
        String rejectorName,
        OffsetDateTime rejectedAt,
        String rejectComment,
        int workItemMinutesTotal
) {
}
