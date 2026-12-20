package jp.co.ai.learning.lab.backend.service;

import java.util.Set;
import java.util.stream.Collectors;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.ManagerGroupPermissionRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
/** 日報に対する権限判定を提供します。 */
public class AuthorizationService {

  private final ManagerGroupPermissionRepository managerGroupPermissionRepository;

  /** AuthorizationServiceを初期化します。 */
  public AuthorizationService(ManagerGroupPermissionRepository managerGroupPermissionRepository) {
    this.managerGroupPermissionRepository = managerGroupPermissionRepository;
  }

  /** 利用者が社員権限であることを検証します。 */
  public void requireEmployee(AppPrincipal principal) {
    if (principal.role() != UserRole.EMPLOYEE) {
      throw new AccessDeniedException("この操作は社員のみ実行できます");
    }
  }

  /** 利用者が日報を閲覧できるか判定します。 */
  public boolean canView(AppPrincipal principal, DailyReportEntity report) {
    if (principal.role() == UserRole.ADMIN) {
      return true;
    }
    if (principal.role() == UserRole.EMPLOYEE) {
      return principal.userId().equals(report.getEmployeeUserId());
    }
    return managerGroupIds(principal).contains(report.getGroupId());
  }

  /** 管理者が閲覧可能なグループIDを取得します。 */
  public Set<String> managerGroupIds(AppPrincipal principal) {
    if (principal.role() != UserRole.MANAGER) {
      return Set.of();
    }
    return managerGroupPermissionRepository.findByIdManagerUserId(principal.userId())
        .stream()
        .map(permission -> permission.getId().getGroupId())
        .collect(Collectors.toSet());
  }
}
