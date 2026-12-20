package jp.co.ai.learning.lab.backend.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.ManagerGroupPermissionEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.ManagerGroupPermissionId;
import jp.co.ai.learning.lab.backend.persistence.repository.ManagerGroupPermissionRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 日報閲覧権限の判定を検証します。 */
@ExtendWith(MockitoExtension.class)
class AuthorizationServiceTest {

  @Mock
  private ManagerGroupPermissionRepository managerGroupPermissionRepository;

  private AuthorizationService authorizationService;

  /** テスト対象とモックを初期化します。 */
  @BeforeEach
  void setUp() {
    authorizationService = new AuthorizationService(managerGroupPermissionRepository);
  }

  /** 社員が本人の日報だけ閲覧できることを検証します。 */
  @Test
  void employeeCanOnlyViewOwnReport() {
    AppPrincipal employee = new AppPrincipal("USER-EMP-001", "employee001", "EMP001", "社員", "x", UserRole.EMPLOYEE);
    DailyReportEntity ownReport = new DailyReportEntity();
    ownReport.setEmployeeUserId("USER-EMP-001");
    DailyReportEntity otherReport = new DailyReportEntity();
    otherReport.setEmployeeUserId("USER-EMP-999");

    assertTrue(authorizationService.canView(employee, ownReport));
    assertFalse(authorizationService.canView(employee, otherReport));
  }

  /** 上長が許可グループの日報だけ閲覧できることを検証します。 */
  @Test
  void managerCanViewPermittedGroup() {
    AppPrincipal manager = new AppPrincipal("USER-MGR-001", "manager001", "MGR001", "上長", "x", UserRole.MANAGER);
    ManagerGroupPermissionEntity permission = new ManagerGroupPermissionEntity();
    ManagerGroupPermissionId id = new ManagerGroupPermissionId();
    id.setManagerUserId("USER-MGR-001");
    id.setGroupId("GROUP-001");
    permission.setId(id);
    when(managerGroupPermissionRepository.findByIdManagerUserId("USER-MGR-001"))
        .thenReturn(List.of(permission));

    DailyReportEntity inGroup = new DailyReportEntity();
    inGroup.setGroupId("GROUP-001");
    DailyReportEntity outGroup = new DailyReportEntity();
    outGroup.setGroupId("GROUP-999");

    assertTrue(authorizationService.canView(manager, inGroup));
    assertFalse(authorizationService.canView(manager, outGroup));
  }
}
