package com.example.dailyreport.domain;

public record WorkTimeType(
        String id,
        String name,
        int regularStartMinutes,
        int regularEndMinutes,
        int nightStartMinutes,
        int nightEndMinutes,
        int displayOrder,
        boolean enabled
) {
}
