package com.example.dailyreport.repository;

import com.example.dailyreport.domain.ApprovalStatus;
import com.example.dailyreport.domain.ReportData;
import com.example.dailyreport.domain.ReportItemSaveData;
import com.example.dailyreport.domain.ReportSaveData;
import com.example.dailyreport.domain.ReportWorkItem;
import com.example.dailyreport.domain.UserRole;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ReportRepository {

    private static final String REPORT_COLUMNS = """
            dr.report_id,
            dr.employee_user_id,
            dr.employee_id,
            dr.employee_name,
            dr.group_id,
            dr.group_name,
            dr.report_date,
            dr.holiday_type,
            h.holiday_type_name,
            dr.break_type_id,
            dr.break_type_name,
            dr.work_time_type_id,
            dr.work_time_type_name,
            dr.start_time_minutes,
            dr.end_time_minutes,
            dr.break_minutes,
            dr.work_minutes,
            dr.regular_work_minutes,
            dr.overtime_work_minutes,
            dr.night_work_minutes,
            dr.remarks,
            dr.approval_status,
            dr.submitted_at,
            dr.approver_user_id,
            dr.approver_name,
            dr.approved_at,
            dr.rejector_user_id,
            dr.rejector_name,
            dr.rejected_at,
            dr.reject_comment,
            (
                SELECT COALESCE(SUM(i.work_minutes), 0)
                FROM daily_report_work_items i
                WHERE i.report_id = dr.report_id
            ) AS work_item_minutes_total
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ReportRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ReportData> search(SearchCriteria criteria) {
        StringBuilder sql = new StringBuilder(
                "SELECT " + REPORT_COLUMNS + """

                FROM daily_reports dr
                JOIN holiday_types h ON h.holiday_type = dr.holiday_type
                WHERE dr.report_date BETWEEN :fromDate AND :toDate
                """
        );
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("fromDate", criteria.from())
                .addValue("toDate", criteria.to());

        switch (criteria.role()) {
            case EMPLOYEE -> {
                sql.append(" AND dr.employee_user_id = :currentUserId");
                parameters.addValue("currentUserId", criteria.currentUserId());
            }
            case MANAGER -> {
                sql.append("""
                         AND EXISTS (
                            SELECT 1
                            FROM manager_group_permissions permission
                            WHERE permission.manager_user_id = :currentUserId
                              AND permission.group_id = dr.group_id
                         )
                        """);
                parameters.addValue("currentUserId", criteria.currentUserId());
            }
            case ADMIN -> {
                // All report groups are visible to administrators.
            }
        }
        if (criteria.employeeId() != null) {
            sql.append(" AND dr.employee_id = :employeeId");
            parameters.addValue("employeeId", criteria.employeeId());
        }
        if (criteria.groupId() != null) {
            sql.append(" AND dr.group_id = :groupId");
            parameters.addValue("groupId", criteria.groupId());
        }
        if (criteria.approvalStatus() != null) {
            sql.append(" AND dr.approval_status = :approvalStatus");
            parameters.addValue("approvalStatus", criteria.approvalStatus().name());
        }
        if (criteria.holidayType() != null) {
            sql.append(" AND dr.holiday_type = :holidayType");
            parameters.addValue("holidayType", criteria.holidayType());
        }
        sql.append("""
                 ORDER BY dr.report_date DESC, dr.employee_id, dr.report_id
                """);
        return jdbc.query(sql.toString(), parameters, this::mapReport);
    }

    public Optional<ReportData> findById(String reportId, boolean forUpdate) {
        String lock = forUpdate ? " FOR UPDATE" : "";
        return jdbc.query(
                """
                SELECT %s
                FROM daily_reports dr
                JOIN holiday_types h ON h.holiday_type = dr.holiday_type
                WHERE dr.report_id = :reportId
                """.formatted(REPORT_COLUMNS) + lock,
                new MapSqlParameterSource("reportId", reportId),
                this::mapReport
        ).stream().findFirst();
    }

    public List<ReportWorkItem> findWorkItems(String reportId) {
        return jdbc.query(
                """
                SELECT i.work_item_id,
                       i.project_id,
                       p.project_name,
                       i.work_category_id,
                       c.work_category_name,
                       i.work_minutes,
                       i.display_order
                FROM daily_report_work_items i
                JOIN projects p ON p.project_id = i.project_id
                JOIN work_categories c ON c.work_category_id = i.work_category_id
                WHERE i.report_id = :reportId
                ORDER BY i.display_order, i.work_item_id
                """,
                new MapSqlParameterSource("reportId", reportId),
                (resultSet, rowNumber) -> new ReportWorkItem(
                        resultSet.getString("work_item_id"),
                        resultSet.getString("project_id"),
                        resultSet.getString("project_name"),
                        resultSet.getString("work_category_id"),
                        resultSet.getString("work_category_name"),
                        resultSet.getInt("work_minutes"),
                        resultSet.getInt("display_order")
                )
        );
    }

    public boolean existsForEmployeeAndDate(
            String employeeUserId,
            LocalDate reportDate,
            String excludedReportId
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*)
                FROM daily_reports
                WHERE employee_user_id = :employeeUserId
                  AND report_date = :reportDate
                """);
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("employeeUserId", employeeUserId)
                .addValue("reportDate", reportDate);
        if (excludedReportId != null) {
            sql.append(" AND report_id <> :excludedReportId");
            parameters.addValue("excludedReportId", excludedReportId);
        }
        Integer count = jdbc.queryForObject(sql.toString(), parameters, Integer.class);
        return count != null && count > 0;
    }

    public boolean groupIdExists(String groupId) {
        Boolean exists = jdbc.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1 FROM users WHERE user_role = 'EMPLOYEE' AND group_id = :groupId
                    UNION ALL
                    SELECT 1 FROM daily_reports WHERE group_id = :groupId
                )
                """,
                new MapSqlParameterSource("groupId", groupId),
                Boolean.class
        );
        return Boolean.TRUE.equals(exists);
    }

    public void insert(ReportSaveData report) {
        jdbc.update(
                """
                INSERT INTO daily_reports (
                    report_id, employee_user_id, employee_id, employee_name,
                    group_id, group_name, report_date, holiday_type,
                    break_type_id, break_type_name,
                    work_time_type_id, work_time_type_name,
                    start_time_minutes, end_time_minutes,
                    break_minutes, work_minutes, regular_work_minutes,
                    overtime_work_minutes, night_work_minutes, remarks,
                    approval_status
                ) VALUES (
                    :reportId, :employeeUserId, :employeeId, :employeeName,
                    :groupId, :groupName, :reportDate, :holidayType,
                    :breakTypeId, :breakTypeName,
                    :workTimeTypeId, :workTimeTypeName,
                    :startTimeMinutes, :endTimeMinutes,
                    :breakMinutes, :workMinutes, :regularWorkMinutes,
                    :overtimeWorkMinutes, :nightWorkMinutes, :remarks,
                    :approvalStatus
                )
                """,
                reportParameters(report)
        );
    }

    public void update(ReportSaveData report) {
        jdbc.update(
                """
                UPDATE daily_reports
                SET report_date = :reportDate,
                    holiday_type = :holidayType,
                    break_type_id = :breakTypeId,
                    break_type_name = :breakTypeName,
                    work_time_type_id = :workTimeTypeId,
                    work_time_type_name = :workTimeTypeName,
                    start_time_minutes = :startTimeMinutes,
                    end_time_minutes = :endTimeMinutes,
                    break_minutes = :breakMinutes,
                    work_minutes = :workMinutes,
                    regular_work_minutes = :regularWorkMinutes,
                    overtime_work_minutes = :overtimeWorkMinutes,
                    night_work_minutes = :nightWorkMinutes,
                    remarks = :remarks
                WHERE report_id = :reportId
                """,
                reportParameters(report)
        );
    }

    public void replaceWorkItems(String reportId, List<ReportItemSaveData> items) {
        jdbc.update(
                "DELETE FROM daily_report_work_items WHERE report_id = :reportId",
                new MapSqlParameterSource("reportId", reportId)
        );
        if (items.isEmpty()) {
            return;
        }
        MapSqlParameterSource[] batch = items.stream()
                .map(item -> new MapSqlParameterSource()
                        .addValue("workItemId", item.workItemId())
                        .addValue("reportId", item.reportId())
                        .addValue("projectId", item.projectId())
                        .addValue("workCategoryId", item.workCategoryId())
                        .addValue("workMinutes", item.workMinutes())
                        .addValue("displayOrder", item.displayOrder()))
                .toArray(MapSqlParameterSource[]::new);
        jdbc.batchUpdate(
                """
                INSERT INTO daily_report_work_items (
                    work_item_id, report_id, project_id, work_category_id,
                    work_minutes, display_order
                ) VALUES (
                    :workItemId, :reportId, :projectId, :workCategoryId,
                    :workMinutes, :displayOrder
                )
                """,
                batch
        );
    }

    private MapSqlParameterSource reportParameters(ReportSaveData report) {
        return new MapSqlParameterSource()
                .addValue("reportId", report.reportId())
                .addValue("employeeUserId", report.employeeUserId())
                .addValue("employeeId", report.employeeId())
                .addValue("employeeName", report.employeeName())
                .addValue("groupId", report.groupId())
                .addValue("groupName", report.groupName())
                .addValue("reportDate", report.reportDate())
                .addValue("holidayType", report.holidayType())
                .addValue("breakTypeId", report.breakTypeId())
                .addValue("breakTypeName", report.breakTypeName())
                .addValue("workTimeTypeId", report.workTimeTypeId())
                .addValue("workTimeTypeName", report.workTimeTypeName())
                .addValue("startTimeMinutes", report.startTimeMinutes())
                .addValue("endTimeMinutes", report.endTimeMinutes())
                .addValue("breakMinutes", report.breakMinutes())
                .addValue("workMinutes", report.workMinutes())
                .addValue("regularWorkMinutes", report.regularWorkMinutes())
                .addValue("overtimeWorkMinutes", report.overtimeWorkMinutes())
                .addValue("nightWorkMinutes", report.nightWorkMinutes())
                .addValue("remarks", report.remarks())
                .addValue("approvalStatus", report.approvalStatus().name());
    }

    private ReportData mapReport(ResultSet resultSet, int rowNumber) throws SQLException {
        return new ReportData(
                resultSet.getString("report_id"),
                resultSet.getString("employee_user_id"),
                resultSet.getString("employee_id"),
                resultSet.getString("employee_name"),
                resultSet.getString("group_id"),
                resultSet.getString("group_name"),
                resultSet.getObject("report_date", LocalDate.class),
                resultSet.getString("holiday_type"),
                resultSet.getString("holiday_type_name"),
                resultSet.getString("break_type_id"),
                resultSet.getString("break_type_name"),
                resultSet.getString("work_time_type_id"),
                resultSet.getString("work_time_type_name"),
                nullableInt(resultSet, "start_time_minutes"),
                nullableInt(resultSet, "end_time_minutes"),
                nullableInt(resultSet, "break_minutes"),
                nullableInt(resultSet, "work_minutes"),
                nullableInt(resultSet, "regular_work_minutes"),
                nullableInt(resultSet, "overtime_work_minutes"),
                nullableInt(resultSet, "night_work_minutes"),
                resultSet.getString("remarks"),
                ApprovalStatus.valueOf(resultSet.getString("approval_status")),
                resultSet.getObject("submitted_at", OffsetDateTime.class),
                resultSet.getString("approver_user_id"),
                resultSet.getString("approver_name"),
                resultSet.getObject("approved_at", OffsetDateTime.class),
                resultSet.getString("rejector_user_id"),
                resultSet.getString("rejector_name"),
                resultSet.getObject("rejected_at", OffsetDateTime.class),
                resultSet.getString("reject_comment"),
                resultSet.getInt("work_item_minutes_total")
        );
    }

    private static Integer nullableInt(ResultSet resultSet, String column) throws SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? null : value;
    }

    public record SearchCriteria(
            UserRole role,
            String currentUserId,
            LocalDate from,
            LocalDate to,
            String employeeId,
            String groupId,
            ApprovalStatus approvalStatus,
            String holidayType
    ) {
    }
}
