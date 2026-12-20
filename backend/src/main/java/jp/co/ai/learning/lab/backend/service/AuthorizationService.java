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
public class AuthorizationService {

  private final ManagerGroupPermissionRepository managerGroupPermissionRepository;

  public AuthorizationService(ManagerGroupPermissionRepository managerGroupPermissionRepository) {
    this.managerGroupPermissionRepository = managerGroupPermissionRepository;
  }

  public void requireEmployee(AppPrincipal principal) {
    if (principal.role() != UserRole.EMPLOYEE) {
      throw new AccessDeniedException("Only employees can perform this operation");
    }
  }

  public boolean canView(AppPrincipal principal, DailyReportEntity report) {
    if (principal.role() == UserRole.ADMIN) {
      return true;
    }
    if (principal.role() == UserRole.EMPLOYEE) {
      return principal.userId().equals(report.getEmployeeUserId());
    }
    return managerGroupIds(principal).contains(report.getGroupId());
  }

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
