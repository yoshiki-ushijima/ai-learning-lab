package com.example.dailyreport;

import com.example.dailyreport.domain.ApprovalStatus;
import com.example.dailyreport.domain.ReportItemSaveData;
import com.example.dailyreport.domain.ReportSaveData;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.ReportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RepositoryEdgeCaseIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private MasterRepository masterRepository;

    @Autowired
    private ReportRepository reportRepository;

    @Test
    void masterQueriesHandleDisabledOptionsEmptyPeriodsAndHistoricalGroups() {
        jdbc.update("""
                INSERT INTO projects (
                    project_id, project_name, display_order, enabled
                ) VALUES ('PROJECT-DISABLED', '無効案件', 9, FALSE)
                """);
        jdbc.update("""
                INSERT INTO work_categories (
                    work_category_id, work_category_name, display_order, enabled
                ) VALUES ('CATEGORY-DISABLED', '無効分類', 9, FALSE)
                """);
        jdbc.update("""
                INSERT INTO break_types (
                    break_type_id, break_type_name, display_order, enabled
                ) VALUES ('BREAK-EMPTY', '期間なし休憩', 9, TRUE)
                """);
        insertReport(
                "REPORT-LEGACY",
                "EMPLOYEE-1",
                "E001",
                "社員 一",
                "LEGACY-GROUP",
                "旧グループ",
                "2026-01-15",
                "DRAFT"
        );

        assertThat(masterRepository.findEnabledProject("PROJECT-001")).isPresent();
        assertThat(masterRepository.findEnabledProject("PROJECT-DISABLED")).isEmpty();
        assertThat(masterRepository.findEnabledWorkCategory("CATEGORY-001")).isPresent();
        assertThat(masterRepository.findEnabledWorkCategory("CATEGORY-DISABLED")).isEmpty();
        assertThat(masterRepository.findBreakTypes())
                .filteredOn(type -> type.id().equals("BREAK-EMPTY"))
                .singleElement()
                .satisfies(type -> assertThat(type.periods()).isEmpty());
        assertThat(masterRepository.findHistoricalGroupCandidates(
                List.of("LEGACY-GROUP")
        )).singleElement().satisfies(candidate -> {
            assertThat(candidate.groupName()).isEqualTo("旧グループ");
            assertThat(candidate.reportDate()).isEqualTo(LocalDate.of(2026, 1, 15));
        });
    }

    @Test
    @Transactional
    void reportQueriesComposeFiltersAndSupportExcludedDatesAndReplacement() {
        insertReport(
                "REPORT-TARGET",
                "EMPLOYEE-2",
                "E002",
                "社員 二",
                "GROUP-2",
                "第二開発グループ",
                "2026-12-12",
                "DRAFT"
        );
        insertReport(
                "REPORT-OTHER",
                "EMPLOYEE-1",
                "E001",
                "社員 一",
                "GROUP-1",
                "第一開発グループ",
                "2026-12-11",
                "APPROVED"
        );
        ReportRepository.SearchCriteria criteria = new ReportRepository.SearchCriteria(
                UserRole.ADMIN,
                "ADMIN-1",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                "E002",
                "GROUP-2",
                ApprovalStatus.DRAFT,
                "PAID_LEAVE"
        );

        assertThat(reportRepository.search(criteria))
                .extracting(report -> report.reportId())
                .containsExactly("REPORT-TARGET");
        assertThat(reportRepository.findById("REPORT-TARGET", true)).isPresent();
        assertThat(reportRepository.existsForEmployeeAndDate(
                "EMPLOYEE-2",
                LocalDate.of(2026, 12, 12),
                null
        )).isTrue();
        assertThat(reportRepository.existsForEmployeeAndDate(
                "EMPLOYEE-2",
                LocalDate.of(2026, 12, 12),
                "REPORT-TARGET"
        )).isFalse();
        assertThat(reportRepository.groupIdExists("GROUP-2")).isTrue();
        assertThat(reportRepository.groupIdExists("UNKNOWN")).isFalse();

        ReportSaveData update = new ReportSaveData(
                "REPORT-TARGET",
                "EMPLOYEE-2",
                "E002",
                "社員 二",
                "GROUP-2",
                "第二開発グループ",
                LocalDate.of(2026, 12, 13),
                "PAID_LEAVE",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "移動",
                ApprovalStatus.DRAFT
        );
        reportRepository.update(update);
        reportRepository.replaceWorkItems("REPORT-TARGET", List.of(
                new ReportItemSaveData(
                        "ITEM-EDGE",
                        "REPORT-TARGET",
                        "PROJECT-001",
                        "CATEGORY-001",
                        30,
                        1
                )
        ));

        assertThat(reportRepository.findById("REPORT-TARGET", false))
                .get()
                .satisfies(report -> {
                    assertThat(report.reportDate())
                            .isEqualTo(LocalDate.of(2026, 12, 13));
                    assertThat(report.remarks()).isEqualTo("移動");
                    assertThat(report.workItemMinutesTotal()).isEqualTo(30);
                });
        assertThat(reportRepository.findWorkItems("REPORT-TARGET"))
                .singleElement()
                .satisfies(item -> assertThat(item.workMinutes()).isEqualTo(30));

        reportRepository.replaceWorkItems("REPORT-TARGET", List.of());
        assertThat(reportRepository.findWorkItems("REPORT-TARGET")).isEmpty();
    }
}
