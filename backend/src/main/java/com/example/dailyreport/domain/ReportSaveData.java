package com.example.dailyreport.domain;

import java.time.LocalDate;

public record ReportSaveData(
        String reportId,
        String employeeUserId,
        String employeeId,
        String employeeName,
        String groupId,
        String groupName,
        LocalDate reportDate,
        String holidayType,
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
        ApprovalStatus approvalStatus
) {
}
