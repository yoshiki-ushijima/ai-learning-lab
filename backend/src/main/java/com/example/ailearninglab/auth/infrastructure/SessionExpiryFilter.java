/** 概要: 保護APIの前に30分期限を検査し、成功した業務APIだけを延長する。How: セッション属性の最終業務アクセスだけを使い、認証APIを対象外にする。 */
package com.example.ailearninglab.auth.infrastructure;

import com.example.ailearninglab.auth.application.AuthenticatedSession;
import com.example.ailearninglab.auth.application.SessionActivityPolicy;
import com.example.ailearninglab.shared.presentation.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

public class SessionExpiryFilter extends OncePerRequestFilter {
  private final SessionActivityPolicy policy;
  private final Clock clock;
  private final ObjectMapper mapper;
  private final SessionCsrfTokenRepository csrfTokenRepository;

  public SessionExpiryFilter(
      SessionActivityPolicy policy,
      Clock clock,
      ObjectMapper mapper,
      SessionCsrfTokenRepository csrfTokenRepository) {
    this.policy = policy;
    this.clock = clock;
    this.mapper = mapper;
    this.csrfTokenRepository = csrfTokenRepository;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = pathWithinApplication(request);
    return !path.startsWith("/api/")
        || path.equals("/api/auth/login")
        || path.equals("/api/auth/csrf");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    HttpSession session = request.getSession(false);
    AuthenticatedSession authenticatedSession = authenticatedSession(session);
    Instant now = clock.instant();

    if (authenticatedSession != null
        && policy.isExpired(authenticatedSession.lastBusinessAccessAt(), now)) {
      invalidate(session);
      SecurityContextHolder.clearContext();
      clearCsrfCookie(request, response);
      ApiError.write(response, mapper, 401, ApiError.of("SESSION_EXPIRED"));
      return;
    }

    chain.doFilter(request, response);

    if (authenticatedSession != null
        && policy.extendsSession(pathWithinApplication(request), response.getStatus())) {
      try {
        session.setAttribute(
            AuthenticatedSession.SESSION_ATTRIBUTE,
            authenticatedSession.withLastBusinessAccessAt(now));
      } catch (IllegalStateException ignored) {
        // ログアウト等で同じ要求中にセッションが破棄された場合は延長しない。
      }
    }
  }

  private static String pathWithinApplication(HttpServletRequest request) {
    String uri = request.getRequestURI();
    String contextPath = request.getContextPath();
    if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
      return uri.substring(contextPath.length());
    }
    return uri;
  }

  private static AuthenticatedSession authenticatedSession(HttpSession session) {
    if (session == null) return null;
    Object value = session.getAttribute(AuthenticatedSession.SESSION_ATTRIBUTE);
    return value instanceof AuthenticatedSession authenticated ? authenticated : null;
  }

  private static void invalidate(HttpSession session) {
    try {
      session.invalidate();
    } catch (IllegalStateException ignored) {
      // 既に無効化されたセッションは、期限切れ応答を優先してそのまま扱う。
    }
  }

  private void clearCsrfCookie(HttpServletRequest request, HttpServletResponse response) {
    try {
      csrfTokenRepository.saveToken(null, request, response);
    } catch (IllegalStateException ignored) {
      // セッション破棄後でもCookie削除を最善努力で行う。
    }
  }
}
