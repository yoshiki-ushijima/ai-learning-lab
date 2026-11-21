package com.example.dailyreport.domain;

public record HolidayType(
        String code,
        String name,
        boolean requiresWorkTime,
        boolean allowsWorkItems,
        int displayOrder,
        boolean enabled
) {
}
