package jp.co.ai.learning.lab.backend.web;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import jp.co.ai.learning.lab.backend.persistence.entity.UserEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import jp.co.ai.learning.lab.backend.web.dto.auth.LoginRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;

/** 認証コントローラーの主要分岐を検証します。 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  @Mock private AuthenticationManager authenticationManager;
  @Mock private UserRepository userRepository;

  /** テスト後に認証文脈を初期化します。 */
  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  /** CSRF応答が入力トークンを反映することを検証します。 */
  @Test
  void csrf_returnsTokenValues() {
    AuthController controller = new AuthController(authenticationManager, userRepository);
    CsrfToken token = new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "abc");

    var response = controller.csrf(token);

    assertEquals("abc", response.token());
    assertEquals("X-CSRF-TOKEN", response.headerName());
  }

  /** ログイン成功時に利用者応答を返すことを検証します。 */
  @Test
  void login_returnsAuthUserResponseOnSuccess() {
    AuthController controller = new AuthController(authenticationManager, userRepository);
    AppPrincipal principal = new AppPrincipal("U1", "login1", "E1", "利用者", "hash", UserRole.EMPLOYEE);
    TestingAuthenticationToken authentication = new TestingAuthenticationToken(principal, null, "ROLE_EMPLOYEE");
    when(authenticationManager.authenticate(org.mockito.ArgumentMatchers.any())).thenReturn(authentication);
    when(userRepository.findById("U1")).thenReturn(Optional.of(user("U1", "login1")));
    MockHttpServletRequest request = new MockHttpServletRequest();

    var response = controller.login(new LoginRequest("login1", "password"), request);

    assertEquals("U1", response.userId());
    assertEquals("E1", response.employeeId());
  }

  /** 不正入力のログインを拒否することを検証します。 */
  @Test
  void login_rejectsInvalidInput() {
    AuthController controller = new AuthController(authenticationManager, userRepository);
    MockHttpServletRequest request = new MockHttpServletRequest();

    assertThrows(ApiValidationException.class, () -> controller.login(new LoginRequest("bad id", "pw"), request));
  }

  /** 認証失敗時に業務バリデーションエラーへ変換することを検証します。 */
  @Test
  void login_mapsBadCredentialsToValidationError() {
    AuthController controller = new AuthController(authenticationManager, userRepository);
    when(authenticationManager.authenticate(org.mockito.ArgumentMatchers.any()))
        .thenThrow(new BadCredentialsException("bad"));

    assertThrows(ApiValidationException.class, () ->
        controller.login(new LoginRequest("login1", "password"), new MockHttpServletRequest()));
  }

  /** ログインIDのフル桁±1境界を検証します。 */
  @Test
  void validateLoginInput_checksLoginIdLengthBoundaries() throws Exception {
    AuthController controller = new AuthController(authenticationManager, userRepository);

    assertDoesNotThrow(() -> invokeValidate(controller, new LoginRequest("a".repeat(79), "password")));
    assertDoesNotThrow(() -> invokeValidate(controller, new LoginRequest("a".repeat(80), "password")));
    assertDoesNotThrow(() -> invokeValidate(controller, new LoginRequest("a".repeat(81), "password")));
    // 81文字の上限違反はBean Validationで検証する。
  }

  /** パスワードの文字数・UTF-8バイト長フル桁±1を検証します。 */
  @Test
  void validateLoginInput_checksPasswordLengthBoundaries() throws Exception {
    AuthController controller = new AuthController(authenticationManager, userRepository);

    assertDoesNotThrow(() -> invokeValidate(controller, new LoginRequest("login1", "a".repeat(72))));
    assertThrows(ApiValidationException.class, () -> invokeValidate(controller, new LoginRequest("login1", "a".repeat(73))));
    assertDoesNotThrow(() -> invokeValidate(controller, new LoginRequest("login1", "日".repeat(24))));
    assertThrows(ApiValidationException.class, () -> invokeValidate(controller, new LoginRequest("login1", "日".repeat(25))));
  }

  /** 非公開入力検証を単体テスト用に呼び出します。 */
  private void invokeValidate(AuthController controller, LoginRequest request) throws Exception {
    Method method = AuthController.class.getDeclaredMethod("validateLoginInput", LoginRequest.class);
    method.setAccessible(true);
    try {
      method.invoke(controller, request);
    } catch (InvocationTargetException ex) {
      if (ex.getCause() instanceof Exception cause) {
        throw cause;
      }
      throw ex;
    }
  }

  /** 利用者エンティティを生成します。 */
  private UserEntity user(String userId, String loginId) {
    UserEntity user = new UserEntity();
    user.setUserId(userId);
    user.setEmployeeId("E1");
    user.setLoginId(loginId);
    user.setUserName("利用者");
    user.setUserRole(UserRole.EMPLOYEE);
    return user;
  }
}
