package jp.co.ai.learning.lab.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class BusinessSessionTimeoutFilter extends OncePerRequestFilter {

  static final String LAST_SUCCESSFUL_ACCESS = "LAST_SUCCESSFUL_BUSINESS_ACCESS";
  private static final Duration TIMEOUT = Duration.ofMinutes(30);

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI();
    return !path.startsWith("/api/")
        || path.equals("/api/auth/login")
        || path.equals("/api/auth/logout")
        || path.equals("/api/auth/me")
        || path.equals("/api/auth/csrf");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated()) {
      filterChain.doFilter(request, response);
      return;
    }

    HttpSession session = request.getSession(false);
    Instant lastAccess = session == null ? null : (Instant) session.getAttribute(LAST_SUCCESSFUL_ACCESS);
    if (lastAccess == null || Duration.between(lastAccess, Instant.now()).compareTo(TIMEOUT) >= 0) {
      if (session != null) {
        session.invalidate();
      }
      SecurityContextHolder.clearContext();
      response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.getWriter().write("{\"code\":\"SESSION_EXPIRED\",\"message\":\"セッションの有効期限が切れました。再ログインしてください。\"}");
      return;
    }

    filterChain.doFilter(request, response);
    if (response.getStatus() < 400) {
      HttpSession currentSession = request.getSession(false);
      if (currentSession != null) {
        currentSession.setAttribute(LAST_SUCCESSFUL_ACCESS, Instant.now());
      }
    }
  }
}
