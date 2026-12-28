package jp.co.ai.learning.lab.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** 業務セッション有効期限フィルターを検証します。 */
class BusinessSessionTimeoutFilterTest {

  /** テスト後に認証文脈を初期化します。 */
  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  /** 有効期限切れセッションを401で拒否することを検証します。 */
  @Test
  void rejectsExpiredSession() throws Exception {
    BusinessSessionTimeoutFilter filter = new BusinessSessionTimeoutFilter();
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(BusinessSessionTimeoutFilter.LAST_SUCCESSFUL_ACCESS, Instant.now().minusSeconds(31 * 60L));
    request.setSession(session);
    SecurityContextHolder.getContext().setAuthentication(authenticatedToken());

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(401, response.getStatus());
    assertTrue(response.getContentAsString().contains("SESSION_EXPIRED"));
  }

  /** 正常レスポンス時に最終アクセス時刻を更新することを検証します。 */
  @Test
  void updatesLastAccessOnSuccessfulResponse() throws Exception {
    BusinessSessionTimeoutFilter filter = new BusinessSessionTimeoutFilter();
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockHttpSession session = new MockHttpSession();
    Instant old = Instant.now().minusSeconds(60);
    session.setAttribute(BusinessSessionTimeoutFilter.LAST_SUCCESSFUL_ACCESS, old);
    request.setSession(session);
    SecurityContextHolder.getContext().setAuthentication(authenticatedToken());

    filter.doFilter(request, response, new MockFilterChain());

    Instant updated = (Instant) session.getAttribute(BusinessSessionTimeoutFilter.LAST_SUCCESSFUL_ACCESS);
    assertTrue(updated.isAfter(old));
  }

  /** 認証済みトークンを生成します。 */
  private TestingAuthenticationToken authenticatedToken() {
    AppPrincipal principal = new AppPrincipal("U1", "login1", "E1", "社員", "hash", UserRole.EMPLOYEE);
    TestingAuthenticationToken token = new TestingAuthenticationToken(principal, null, "ROLE_EMPLOYEE");
    token.setAuthenticated(true);
    return token;
  }
}
