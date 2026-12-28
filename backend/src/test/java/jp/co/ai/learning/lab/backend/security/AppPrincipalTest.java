package jp.co.ai.learning.lab.backend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jp.co.ai.learning.lab.backend.domain.UserRole;
import org.junit.jupiter.api.Test;

/** 認証主体の属性公開を検証します。 */
class AppPrincipalTest {

  /** 権限と基本属性が正しく返ることを検証します。 */
  @Test
  void exposesCoreProperties() {
    AppPrincipal principal = new AppPrincipal("U1", "login1", "E1", "利用者1", "hash", UserRole.MANAGER);

    assertEquals("U1", principal.userId());
    assertEquals("E1", principal.employeeId());
    assertEquals("利用者1", principal.userName());
    assertEquals("login1", principal.getUsername());
    assertEquals("hash", principal.getPassword());
    assertEquals("ROLE_MANAGER", principal.getAuthorities().iterator().next().getAuthority());
  }
}
