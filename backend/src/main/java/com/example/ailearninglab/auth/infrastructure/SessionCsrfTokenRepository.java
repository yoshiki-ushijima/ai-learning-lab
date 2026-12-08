/** 概要: セッション保持のCSRFトークンとXSRF-TOKEN Cookieを同期する。How: トークンをセッション属性に保存し、SPAが読めるCookieへ払い出す。 */
package com.example.ailearninglab.auth.infrastructure;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;

public class SessionCsrfTokenRepository implements CsrfTokenRepository {
  public static final String COOKIE_NAME = "XSRF-TOKEN";
  public static final String HEADER_NAME = "X-XSRF-TOKEN";
  public static final String PARAMETER_NAME = "_csrf";
  public static final String SESSION_ATTRIBUTE = "auth.csrfToken";

  private final boolean secureCookie;

  public SessionCsrfTokenRepository(boolean secureCookie) {
    this.secureCookie = secureCookie;
  }

  @Override
  public CsrfToken generateToken(HttpServletRequest request) {
    return new DefaultCsrfToken(HEADER_NAME, PARAMETER_NAME, UUID.randomUUID().toString());
  }

  @Override
  public void saveToken(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
    if (token == null) {
      HttpSession session = request.getSession(false);
      if (session != null) session.removeAttribute(SESSION_ATTRIBUTE);
      Cookie empty = cookie("");
      empty.setMaxAge(0);
      response.addCookie(empty);
      return;
    }

    HttpSession session = request.getSession(true);
    session.setAttribute(SESSION_ATTRIBUTE, token.getToken());
    response.addCookie(cookie(token.getToken()));
  }

  @Override
  public CsrfToken loadToken(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session == null) return null;
    String value = (String) session.getAttribute(SESSION_ATTRIBUTE);
    return value == null ? null : new DefaultCsrfToken(HEADER_NAME, PARAMETER_NAME, value);
  }

  private Cookie cookie(String value) {
    Cookie cookie = new Cookie(COOKIE_NAME, value);
    cookie.setHttpOnly(false);
    cookie.setSecure(secureCookie);
    cookie.setPath("/");
    cookie.setAttribute("SameSite", "Lax");
    return cookie;
  }
}
