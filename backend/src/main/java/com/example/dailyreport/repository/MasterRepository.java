package com.example.dailyreport.repository;

import com.example.dailyreport.domain.BreakPeriod;
import com.example.dailyreport.domain.BreakType;
import com.example.dailyreport.domain.HolidayType;
import com.example.dailyreport.domain.MasterOption;
import com.example.dailyreport.domain.WorkTimeType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class MasterRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public MasterRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<MasterOption> findEnabledProjects() {
        return jdbc.query(
                """
                SELECT project_id AS id, project_name AS name, display_order, enabled
                FROM projects
                WHERE enabled = TRUE
                ORDER BY display_order, project_id
                """,
                (resultSet, rowNumber) -> new MasterOption(
                        resultSet.getString("id"),
                        resultSet.getString("name"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        );
    }

    public List<MasterOption> findEnabledWorkCategories() {
        return jdbc.query(
                """
                SELECT work_category_id AS id,
                       work_category_name AS name,
                       display_order,
                       enabled
                FROM work_categories
                WHERE enabled = TRUE
                ORDER BY display_order, work_category_id
                """,
                (resultSet, rowNumber) -> new MasterOption(
                        resultSet.getString("id"),
                        resultSet.getString("name"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        );
    }

    public Optional<MasterOption> findEnabledProject(String projectId) {
        return jdbc.query(
                """
                SELECT project_id AS id, project_name AS name, display_order, enabled
                FROM projects
                WHERE project_id = :id AND enabled = TRUE
                """,
                new MapSqlParameterSource("id", projectId),
                (resultSet, rowNumber) -> new MasterOption(
                        resultSet.getString("id"),
                        resultSet.getString("name"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        ).stream().findFirst();
    }

    public Optional<MasterOption> findEnabledWorkCategory(String workCategoryId) {
        return jdbc.query(
                """
                SELECT work_category_id AS id,
                       work_category_name AS name,
                       display_order,
                       enabled
                FROM work_categories
                WHERE work_category_id = :id AND enabled = TRUE
                """,
                new MapSqlParameterSource("id", workCategoryId),
                (resultSet, rowNumber) -> new MasterOption(
                        resultSet.getString("id"),
                        resultSet.getString("name"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        ).stream().findFirst();
    }

    public List<HolidayType> findAllHolidayTypes() {
        return jdbc.query(
                """
                SELECT holiday_type, holiday_type_name, requires_work_time,
                       allows_work_items, display_order, enabled
                FROM holiday_types
                ORDER BY display_order, holiday_type
                """,
                (resultSet, rowNumber) -> new HolidayType(
                        resultSet.getString("holiday_type"),
                        resultSet.getString("holiday_type_name"),
                        resultSet.getBoolean("requires_work_time"),
                        resultSet.getBoolean("allows_work_items"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        );
    }

    public Optional<HolidayType> findHolidayType(String code) {
        return jdbc.query(
                """
                SELECT holiday_type, holiday_type_name, requires_work_time,
                       allows_work_items, display_order, enabled
                FROM holiday_types
                WHERE holiday_type = :code
                """,
                new MapSqlParameterSource("code", code),
                (resultSet, rowNumber) -> new HolidayType(
                        resultSet.getString("holiday_type"),
                        resultSet.getString("holiday_type_name"),
                        resultSet.getBoolean("requires_work_time"),
                        resultSet.getBoolean("allows_work_items"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        ).stream().findFirst();
    }

    public Optional<BreakType> findBreakType(String breakTypeId) {
        Optional<BreakType> type = jdbc.query(
                """
                SELECT break_type_id, break_type_name, display_order, enabled
                FROM break_types
                WHERE break_type_id = :id
                """,
                new MapSqlParameterSource("id", breakTypeId),
                (resultSet, rowNumber) -> new BreakType(
                        resultSet.getString("break_type_id"),
                        resultSet.getString("break_type_name"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled"),
                        List.of()
                )
        ).stream().findFirst();
        if (type.isEmpty()) {
            return Optional.empty();
        }
        List<BreakPeriod> periods = jdbc.query(
                """
                SELECT start_minutes, end_minutes
                FROM break_type_periods
                WHERE break_type_id = :id
                ORDER BY display_order
                """,
                new MapSqlParameterSource("id", breakTypeId),
                (resultSet, rowNumber) -> new BreakPeriod(
                        resultSet.getInt("start_minutes"),
                        resultSet.getInt("end_minutes")
                )
        );
        BreakType found = type.get();
        return Optional.of(new BreakType(
                found.id(),
                found.name(),
                found.displayOrder(),
                found.enabled(),
                List.copyOf(periods)
        ));
    }

    public List<BreakType> findBreakTypes() {
        List<BreakTypeRow> rows = jdbc.query(
                """
                SELECT b.break_type_id, b.break_type_name, b.display_order, b.enabled,
                       p.start_minutes, p.end_minutes, p.display_order AS period_order
                FROM break_types b
                LEFT JOIN break_type_periods p ON p.break_type_id = b.break_type_id
                ORDER BY b.display_order, b.break_type_id, p.display_order
                """,
                (resultSet, rowNumber) -> new BreakTypeRow(
                        resultSet.getString("break_type_id"),
                        resultSet.getString("break_type_name"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled"),
                        nullableInt(resultSet, "start_minutes"),
                        nullableInt(resultSet, "end_minutes")
                )
        );
        Map<String, BreakType> types = new LinkedHashMap<>();
        rows.forEach(row -> {
            BreakType existing = types.get(row.id());
            List<BreakPeriod> periods = existing == null
                    ? new ArrayList<>()
                    : new ArrayList<>(existing.periods());
            if (row.startMinutes() != null && row.endMinutes() != null) {
                periods.add(new BreakPeriod(row.startMinutes(), row.endMinutes()));
            }
            types.put(row.id(), new BreakType(
                    row.id(), row.name(), row.displayOrder(), row.enabled(), List.copyOf(periods)
            ));
        });
        return List.copyOf(types.values());
    }

    public Optional<WorkTimeType> findWorkTimeType(String workTimeTypeId) {
        return jdbc.query(
                """
                SELECT work_time_type_id, work_time_type_name,
                       regular_start_minutes, regular_end_minutes,
                       night_start_minutes, night_end_minutes,
                       display_order, enabled
                FROM work_time_types
                WHERE work_time_type_id = :id
                """,
                new MapSqlParameterSource("id", workTimeTypeId),
                (resultSet, rowNumber) -> new WorkTimeType(
                        resultSet.getString("work_time_type_id"),
                        resultSet.getString("work_time_type_name"),
                        resultSet.getInt("regular_start_minutes"),
                        resultSet.getInt("regular_end_minutes"),
                        resultSet.getInt("night_start_minutes"),
                        resultSet.getInt("night_end_minutes"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        ).stream().findFirst();
    }

    public List<WorkTimeType> findWorkTimeTypes() {
        return jdbc.query(
                """
                SELECT work_time_type_id, work_time_type_name,
                       regular_start_minutes, regular_end_minutes,
                       night_start_minutes, night_end_minutes,
                       display_order, enabled
                FROM work_time_types
                ORDER BY display_order, work_time_type_id
                """,
                (resultSet, rowNumber) -> new WorkTimeType(
                        resultSet.getString("work_time_type_id"),
                        resultSet.getString("work_time_type_name"),
                        resultSet.getInt("regular_start_minutes"),
                        resultSet.getInt("regular_end_minutes"),
                        resultSet.getInt("night_start_minutes"),
                        resultSet.getInt("night_end_minutes"),
                        resultSet.getInt("display_order"),
                        resultSet.getBoolean("enabled")
                )
        );
    }

    public List<CurrentGroupCandidate> findCurrentGroupCandidates(List<String> groupIds) {
        String scope = groupIds.isEmpty() ? "" : " AND group_id IN (:groupIds)";
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        if (!groupIds.isEmpty()) {
            parameters.addValue("groupIds", groupIds);
        }
        return jdbc.query(
                """
                SELECT group_id, group_name, updated_at, user_id
                FROM users
                WHERE user_role = 'EMPLOYEE'
                  AND group_id IS NOT NULL
                  AND group_name IS NOT NULL
                """.strip() + scope + " ORDER BY updated_at DESC, user_id",
                parameters,
                (resultSet, rowNumber) -> new CurrentGroupCandidate(
                        resultSet.getString("group_id"),
                        resultSet.getString("group_name"),
                        resultSet.getObject("updated_at", OffsetDateTime.class),
                        resultSet.getString("user_id")
                )
        );
    }

    public List<HistoricalGroupCandidate> findHistoricalGroupCandidates(List<String> groupIds) {
        String scope = groupIds.isEmpty() ? "" : " WHERE group_id IN (:groupIds)";
        MapSqlParameterSource parameters = new MapSqlParameterSource();
        if (!groupIds.isEmpty()) {
            parameters.addValue("groupIds", groupIds);
        }
        return jdbc.query(
                """
                SELECT group_id, group_name, report_date, report_id
                FROM daily_reports
                """.strip() + scope + " ORDER BY report_date DESC, report_id",
                parameters,
                (resultSet, rowNumber) -> new HistoricalGroupCandidate(
                        resultSet.getString("group_id"),
                        resultSet.getString("group_name"),
                        resultSet.getObject("report_date", LocalDate.class),
                        resultSet.getString("report_id")
                )
        );
    }

    private static Integer nullableInt(java.sql.ResultSet resultSet, String column)
            throws java.sql.SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? null : value;
    }

    public record CurrentGroupCandidate(
            String groupId,
            String groupName,
            OffsetDateTime updatedAt,
            String userId
    ) {
    }

    public record HistoricalGroupCandidate(
            String groupId,
            String groupName,
            LocalDate reportDate,
            String reportId
    ) {
    }

    private record BreakTypeRow(
            String id,
            String name,
            int displayOrder,
            boolean enabled,
            Integer startMinutes,
            Integer endMinutes
    ) {
    }
}
