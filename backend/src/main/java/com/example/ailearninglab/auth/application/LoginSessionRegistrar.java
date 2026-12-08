/** 概要: ログイン成功時のセッション固定化対策とCSRF再生成を行う。How: 旧セッションを破棄し、新しいセッション・SecurityContext・CSRFトークンを確立する。 */
package com.example.ailearninglab.auth.application;

import com.example.ailearninglab.auth.infrastructure.SessionCsrfTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;

public class LoginSessionRegistrar {
  private final SecurityContextRepository securityContextRepository;
  private final SessionCsrfTokenRepository csrfTokenRepository;

  public LoginSessionRegistrar(
      SecurityContextRepository securityContextRepository,
      SessionCsrfTokenRepository csrfTokenRepository) {
    this.securityContextRepository = securityContextRepository;
    this.csrfTokenRepository = csrfTokenRepository;
  }

  /** 概要: 認証成功後の新しいセッションを確立する。How: 旧セッションを無効化してから属性・SecurityContext・CSRFを保存する。 */
  public void register(
      String userId, Instant now, HttpServletRequest request, HttpServletResponse response) {
    HttpSession oldSession = request.getSession(false);
    if (oldSession != null) oldSession.invalidate();
    HttpSession session = request.getSession(true);
    session.setAttribute(
        AuthenticatedSession.SESSION_ATTRIBUTE, new AuthenticatedSession(userId, now, now));

    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    securityContextRepository.saveContext(context, request, response);

    CsrfToken csrfToken = csrfTokenRepository.generateToken(request);
    csrfTokenRepository.saveToken(csrfToken, request, response);
  }
}
