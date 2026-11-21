package com.example.dailyreport.domain;

public record ReportTimeCalculation(
        int breakMinutes,
        int workMinutes,
        int regularWorkMinutes,
        int overtimeWorkMinutes,
        int nightWorkMinutes
) {
}
