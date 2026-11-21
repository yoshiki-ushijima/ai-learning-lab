package com.example.dailyreport.service;

import com.example.dailyreport.domain.BreakPeriod;
import com.example.dailyreport.domain.BreakType;
import com.example.dailyreport.domain.ReportTimeCalculation;
import com.example.dailyreport.domain.WorkTimeType;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TimeCalculationService {

    public ReportTimeCalculation calculate(
            int startMinutes,
            int endMinutes,
            BreakType breakType,
            WorkTimeType workTimeType
    ) {
        if (endMinutes <= startMinutes) {
            throw new IllegalArgumentException("End time must be after start time");
        }

        boolean[] breakMinuteFlags = new boolean[1440];
        for (BreakPeriod period : breakType.periods()) {
            int from = Math.max(startMinutes, period.startMinutes());
            int to = Math.min(endMinutes, period.endMinutes());
            for (int minute = from; minute < to; minute++) {
                breakMinuteFlags[minute] = true;
            }
        }

        int breakMinutes = 0;
        int workMinutes = 0;
        int regularMinutes = 0;
        int overtimeMinutes = 0;
        int nightMinutes = 0;
        for (int minute = startMinutes; minute < endMinutes; minute++) {
            if (breakMinuteFlags[minute]) {
                breakMinutes++;
                continue;
            }
            workMinutes++;
            if (isInside(
                    minute,
                    workTimeType.nightStartMinutes(),
                    workTimeType.nightEndMinutes()
            )) {
                nightMinutes++;
            } else if (minute >= workTimeType.regularStartMinutes()
                    && minute < workTimeType.regularEndMinutes()) {
                regularMinutes++;
            } else {
                overtimeMinutes++;
            }
        }
        return new ReportTimeCalculation(
                breakMinutes,
                workMinutes,
                regularMinutes,
                overtimeMinutes,
                nightMinutes
        );
    }

    private boolean isInside(int minute, int start, int end) {
        if (start == end) {
            return false;
        }
        if (start < end) {
            return minute >= start && minute < end;
        }
        return minute >= start || minute < end;
    }
}
