package com.example.dailyreport.domain;

import java.util.List;

public record BreakType(
        String id,
        String name,
        int displayOrder,
        boolean enabled,
        List<BreakPeriod> periods
) {
}
