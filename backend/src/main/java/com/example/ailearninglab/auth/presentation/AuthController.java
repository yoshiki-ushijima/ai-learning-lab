/** 概要: 認証状態の参照・CSRF取得・ログアウトAPIを提供する。How: 認証境界はSecurityへ任せ、最新利用者情報とセッション破棄だけを行う。 */
package com.example.ailearninglab.auth.presentation;

import com.example.ailearninglab.auth.application.CurrentUser;
import com.example.ailearninglab.auth.application.CurrentUserProvider;
import com.example.ailearninglab.auth.infrastructure.SessionCsrfTokenRepository;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger.Event;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final CurrentUserProvider currentUserProvider;
  private final SessionCsrfTokenRepository csrfTokenRepository;
  private final ApplicationEventLogger events;

  public AuthController(
      CurrentUserProvider currentUserProvider,
      SessionCsrfTokenRepository csrfTokenRepository,
      ApplicationEventLogger events) {
    this.currentUserProvider = currentUserProvider;
    this.csrfTokenRepository = csrfTokenRepository;
    this.events = events;
  }

  /** 概要: 認証済み利用者の最新情報を返す。How: セッションに保存したIDだけを使い、ロール・氏名はDBから取得する。 */
  @GetMapping("/me")
  public ResponseEntity<MeResponse> me(Authentication authentication) {
    CurrentUser user = currentUserProvider.currentUser(authentication.getName());
    return ResponseEntity.ok(new MeResponse(user.userId(), user.userRole(), user.userName()));
  }

  /** 概要: 現在のセッションに紐づくCSRFトークンを返す。How: セッション属性のトークンだけを応答し、CookieはSecurityが払い出す。 */
  @GetMapping("/csrf")
  public CsrfResponse csrf(CsrfToken token) {
    return new CsrfResponse(token.getToken());
  }

  /** 概要: セッションとCSRFを破棄して204を返す。How: セッション無効化・SecurityContext消去・Cookie失効を順に行う。 */
  @PostMapping("/logout")
  public ResponseEntity<Void> logout(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
    events.success(Event.LOGOUT_SUCCEEDED, authentication.getName());
    HttpSession session = request.getSession(false);
    if (session != null) session.invalidate();
    SecurityContextHolder.clearContext();
    csrfTokenRepository.saveToken(null, request, response);
    return ResponseEntity.noContent().build();
  }

  /** 認証済み利用者の応答。パスワード・セッションID・CSRFは含めない。 */
  public record MeResponse(String userId, String userRole, String userName) {}

  /** CSRFトークン応答。Cookie名・ヘッダ名はフロントエンドの固定契約とする。 */
  public record CsrfResponse(String token) {}
}
