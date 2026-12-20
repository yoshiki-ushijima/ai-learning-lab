package jp.co.ai.learning.lab.backend.web.dto.auth;

import jp.co.ai.learning.lab.backend.domain.UserRole;

public record AuthUserResponse(
    String userId,
    String employeeId,
    String loginId,
    String userName,
    UserRole role,
    String groupId,
    String groupName,
    String breakTypeId,
    String breakTypeName,
    String workTimeTypeId,
    String workTimeTypeName
) {
}
