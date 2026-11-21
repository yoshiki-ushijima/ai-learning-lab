package com.example.dailyreport.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ManagerGroupPermissionRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ManagerGroupPermissionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<String> findGroupIds(String managerUserId) {
        return jdbc.query(
                """
                SELECT group_id
                FROM manager_group_permissions
                WHERE manager_user_id = :managerUserId
                ORDER BY group_id
                """,
                new MapSqlParameterSource("managerUserId", managerUserId),
                (resultSet, rowNumber) -> resultSet.getString("group_id")
        );
    }

    public Map<String, List<String>> findAllGroupIds() {
        Map<String, List<String>> result = new LinkedHashMap<>();
        jdbc.query(
                """
                SELECT manager_user_id, group_id
                FROM manager_group_permissions
                ORDER BY manager_user_id, group_id
                """,
                resultSet -> {
                    result.computeIfAbsent(
                            resultSet.getString("manager_user_id"),
                            ignored -> new ArrayList<>()
                    ).add(resultSet.getString("group_id"));
                }
        );
        return result;
    }

    public void insertAll(String managerUserId, List<String> groupIds) {
        if (groupIds.isEmpty()) {
            return;
        }
        MapSqlParameterSource[] batch = groupIds.stream()
                .map(groupId -> new MapSqlParameterSource()
                        .addValue("managerUserId", managerUserId)
                        .addValue("groupId", groupId))
                .toArray(MapSqlParameterSource[]::new);
        jdbc.batchUpdate(
                """
                INSERT INTO manager_group_permissions (manager_user_id, group_id)
                VALUES (:managerUserId, :groupId)
                """,
                batch
        );
    }
}
