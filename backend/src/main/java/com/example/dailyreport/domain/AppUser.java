package com.example.dailyreport.domain;

import java.time.OffsetDateTime;

public record AppUser(
        String userId,
        String employeeId,
        String loginId,
        String passwordHash,
        String employeeName,
        UserRole role,
        String groupId,
        String groupName,
        String breakTypeId,
        String breakTypeName,
        String workTimeTypeId,
        String workTimeTypeName,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
