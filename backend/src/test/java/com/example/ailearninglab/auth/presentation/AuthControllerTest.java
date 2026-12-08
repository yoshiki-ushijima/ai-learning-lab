/** 概要: /me・/csrf・/logout の応答とセッション破棄を固定する。How: Controllerを直接呼び、秘密値やセッションを残さないことを検証する。 */
package com.example.ailearninglab.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ailearninglab.auth.application.AuthenticatedSession;
import com.example.ailearninglab.auth.application.CurrentUser;
import com.example.ailearninglab.auth.application.CurrentUserProvider;
import com.example.ailearninglab.auth.infrastructure.SessionCsrfTokenRepository;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger.Event;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.DefaultCsrfToken;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {
  @Mock private CurrentUserProvider currentUserProvider;
  @Mock private ApplicationEventLogger events;

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void meReturnsTheLatestRoleAndNameForTheAuthenticatedId() {
    when(currentUserProvider.currentUser("U0001"))
        .thenReturn(new CurrentUser("U0001", "MANAGER", "佐藤 花子"));
    AuthController controller =
        new AuthController(currentUserProvider, new SessionCsrfTokenRepository(false), events);

    var response = controller.me(authentication("U0001"));

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(response.getBody())
        .isEqualTo(new AuthController.MeResponse("U0001", "MANAGER", "佐藤 花子"));
  }

  @Test
  void csrfReturnsTheSessionToken() {
    AuthController controller =
        new AuthController(currentUserProvider, new SessionCsrfTokenRepository(false), events);

    var response = controller.csrf(new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "token-value"));

    assertThat(response.token()).isEqualTo("token-value");
  }

  @Test
  void logoutInvalidatesSessionClearsContextAndDeletesTheCsrfCookie() {
    SessionCsrfTokenRepository csrf = new SessionCsrfTokenRepository(false);
    AuthController controller = new AuthController(currentUserProvider, csrf, events);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    var session = request.getSession(true);
    session.setAttribute(
        AuthenticatedSession.SESSION_ATTRIBUTE,
        new AuthenticatedSession("U0001", Instant.now(), Instant.now()));
    session.setAttribute(SessionCsrfTokenRepository.SESSION_ATTRIBUTE, "token-value");
    Authentication auth = authentication("U0001");
    SecurityContextHolder.getContext().setAuthentication(auth);

    var result = controller.logout(request, response, auth);

    assertThat(result.getStatusCode().value()).isEqualTo(204);
    assertThat(request.getSession(false)).isNull();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(response.getCookies())
        .anySatisfy(
            cookie -> {
              assertThat(cookie.getName()).isEqualTo(SessionCsrfTokenRepository.COOKIE_NAME);
              assertThat(cookie.getMaxAge()).isZero();
            });
    verify(events).success(Event.LOGOUT_SUCCEEDED, "U0001");
  }

  private static Authentication authentication(String userId) {
    return UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of());
  }
}
