/** 概要: ログイン成功時のセッション再生成・SecurityContext・CSRF確立を固定する。How: 旧セッション属性が残らず、新セッションだけが認証済みになることを検証する。 */
package com.example.ailearninglab.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ailearninglab.auth.application.AuthenticatedSession;
import com.example.ailearninglab.auth.application.LoginSessionRegistrar;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

class LoginSessionRegistrarTest {
  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void rotatesTheSessionAndStoresOnlyTheApprovedAuthenticationState() {
    SessionCsrfTokenRepository csrf = new SessionCsrfTokenRepository(false);
    SecurityContextRepository securityContexts = new HttpSessionSecurityContextRepository();
    LoginSessionRegistrar registrar = new LoginSessionRegistrar(securityContexts, csrf);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.getSession(true).setAttribute("BEFORE_LOGIN", "must-disappear");
    String oldToken = csrf.generateToken(request).getToken();
    MockHttpServletResponse response = new MockHttpServletResponse();
    Instant now = Instant.parse("2026-11-27T00:00:00Z");

    registrar.register("U0001", now, request, response);

    var session = request.getSession(false);
    assertThat(session.getAttribute("BEFORE_LOGIN")).isNull();
    assertThat(session.getAttribute(AuthenticatedSession.SESSION_ATTRIBUTE))
        .isEqualTo(new AuthenticatedSession("U0001", now, now));
    assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("U0001");
    var newToken = csrf.loadToken(request);
    assertThat(newToken).isNotNull();
    assertThat(newToken.getToken()).isNotEqualTo(oldToken);
    assertThat(response.getCookie(SessionCsrfTokenRepository.COOKIE_NAME)).isNotNull();
  }
}
