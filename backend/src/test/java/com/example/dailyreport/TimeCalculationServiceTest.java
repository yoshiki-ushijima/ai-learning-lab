package com.example.dailyreport;

import com.example.dailyreport.domain.BreakPeriod;
import com.example.dailyreport.domain.BreakType;
import com.example.dailyreport.domain.ReportTimeCalculation;
import com.example.dailyreport.domain.WorkTimeType;
import com.example.dailyreport.service.TimeCalculationService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TimeCalculationServiceTest {

    private final TimeCalculationService service = new TimeCalculationService();

    @Test
    void calculatesBreakRegularOvertimeAndNightWithoutDoubleCounting() {
        BreakType breaks = new BreakType(
                "BREAK",
                "標準",
                1,
                true,
                List.of(new BreakPeriod(720, 780))
        );
        WorkTimeType workTime = new WorkTimeType(
                "TIME",
                "標準",
                540,
                1080,
                1320,
                300,
                1,
                true
        );

        ReportTimeCalculation normal = service.calculate(540, 1080, breaks, workTime);
        assertThat(normal.breakMinutes()).isEqualTo(60);
        assertThat(normal.workMinutes()).isEqualTo(480);
        assertThat(normal.regularWorkMinutes()).isEqualTo(480);
        assertThat(normal.overtimeWorkMinutes()).isZero();
        assertThat(normal.nightWorkMinutes()).isZero();

        ReportTimeCalculation earlyAndNight =
                service.calculate(480, 1439, breaks, workTime);
        assertThat(earlyAndNight.workMinutes()).isEqualTo(899);
        assertThat(
                earlyAndNight.regularWorkMinutes()
                        + earlyAndNight.overtimeWorkMinutes()
                        + earlyAndNight.nightWorkMinutes()
        ).isEqualTo(earlyAndNight.workMinutes());
        assertThat(earlyAndNight.overtimeWorkMinutes()).isEqualTo(300);
        assertThat(earlyAndNight.nightWorkMinutes()).isEqualTo(119);
    }
}
