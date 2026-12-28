package jp.co.ai.learning.lab.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Optional;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** セッション主体整合性フィルターを検証します。 */
@ExtendWith(MockitoExtension.class)
class SessionIdentityFilterTest {

  @Mock private UserRepository userRepository;

  private SessionIdentityFilter filter;

  /** テスト対象を初期化します。 */
  @BeforeEach
  void setUp() {
    filter = new SessionIdentityFilter(userRepository);
  }

  /** テスト後に認証文脈を初期化します。 */
  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  /** 利用者情報が変化した場合に401を返すことを検証します。 */
  @Test
  void rejectsWhenUserIdentityChanged() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    request.setSession(new MockHttpSession());
    MockHttpServletResponse response = new MockHttpServletResponse();
    AppPrincipal principal = principal(UserRole.EMPLOYEE);
    SecurityContextHolder.getContext().setAuthentication(authenticatedToken(principal));
    when(userRepository.findById("U1")).thenReturn(Optional.empty());

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(401, response.getStatus());
    assertTrue(response.getContentAsString().contains("SESSION_IDENTITY_CHANGED"));
  }

  /** 画面側期待ユーザーと不一致なら409を返すことを検証します。 */
  @Test
  void rejectsWhenExpectedUserHeaderMismatches() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    request.addHeader(SessionIdentityFilter.EXPECTED_USER_HEADER, "U-OTHER");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AppPrincipal principal = principal(UserRole.EMPLOYEE);
    SecurityContextHolder.getContext().setAuthentication(authenticatedToken(principal));
    when(userRepository.findById("U1")).thenReturn(Optional.of(userFor(principal)));

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(409, response.getStatus());
    assertTrue(response.getContentAsString().contains("SESSION_USER_CHANGED"));
  }

  /** 整合する場合に通常どおり通過することを検証します。 */
  @Test
  void passesWhenIdentityMatches() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AppPrincipal principal = principal(UserRole.MANAGER);
    SecurityContextHolder.getContext().setAuthentication(authenticatedToken(principal));
    when(userRepository.findById("U1")).thenReturn(Optional.of(userFor(principal)));

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(200, response.getStatus());
  }

  /** 認証主体を生成します。 */
  private AppPrincipal principal(UserRole role) {
    return new AppPrincipal("U1", "login1", "E1", "利用者", "hash", role);
  }

  /** 認証済みトークンを生成します。 */
  private TestingAuthenticationToken authenticatedToken(AppPrincipal principal) {
    TestingAuthenticationToken token = new TestingAuthenticationToken(principal, null, "ROLE_" + principal.role().name());
    token.setAuthenticated(true);
    return token;
  }

  /** DB上の利用者を生成します。 */
  private UserEntity userFor(AppPrincipal principal) {
    UserEntity user = new UserEntity();
    user.setUserId(principal.userId());
    user.setLoginId(principal.getUsername());
    user.setUserRole(principal.role());
    return user;
  }
}
