/** 概要: セッション保持CSRFトークンとCookieの契約を固定する。How: 保存・読出し・破棄・Secure属性をMockServletで検証する。 */
package com.example.ailearninglab.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;

class SessionCsrfTokenRepositoryTest {
  @Test
  void storesTheTokenInSessionAndExposesTheSameValueInANonHttpOnlyCookie() {
    SessionCsrfTokenRepository repository = new SessionCsrfTokenRepository(false);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    CsrfToken token = repository.generateToken(request);

    repository.saveToken(token, request, response);

    assertThat(request.getSession(false).getAttribute(SessionCsrfTokenRepository.SESSION_ATTRIBUTE))
        .isEqualTo(token.getToken());
    assertThat(repository.loadToken(request).getToken()).isEqualTo(token.getToken());
    Cookie cookie = response.getCookie(SessionCsrfTokenRepository.COOKIE_NAME);
    assertThat(cookie).isNotNull();
    assertThat(cookie.getValue()).isEqualTo(token.getToken());
    assertThat(cookie.isHttpOnly()).isFalse();
    assertThat(cookie.getSecure()).isFalse();
    assertThat(cookie.getPath()).isEqualTo("/");
    assertThat(cookie.getAttribute("SameSite")).isEqualTo("Lax");
  }

  @Test
  void marksTheCookieSecureWhenConfigured() {
    SessionCsrfTokenRepository repository = new SessionCsrfTokenRepository(true);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    repository.saveToken(repository.generateToken(request), request, response);

    assertThat(response.getCookie(SessionCsrfTokenRepository.COOKIE_NAME).getSecure()).isTrue();
  }

  @Test
  void clearsBothSessionAndCookieWhenTokenIsNull() {
    SessionCsrfTokenRepository repository = new SessionCsrfTokenRepository(false);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    repository.saveToken(repository.generateToken(request), request, response);

    repository.saveToken(null, request, response);

    assertThat(request.getSession(false).getAttribute(SessionCsrfTokenRepository.SESSION_ATTRIBUTE))
        .isNull();
    assertThat(response.getCookies())
        .anySatisfy(
            cookie -> {
              assertThat(cookie.getName()).isEqualTo(SessionCsrfTokenRepository.COOKIE_NAME);
              assertThat(cookie.getMaxAge()).isZero();
            });
  }

  @Test
  void generatedTokensAreUnpredictable() {
    SessionCsrfTokenRepository repository = new SessionCsrfTokenRepository(false);
    MockHttpServletRequest request = new MockHttpServletRequest();

    assertThat(repository.generateToken(request).getToken())
        .isNotEqualTo(repository.generateToken(request).getToken());
  }
}
