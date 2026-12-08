/** 概要: 資格情報不一致だけを401の共通応答へ変換する。How: 入力検証は共通ハンドラへ任せ、認証失敗の文言を固定する。 */
package com.example.ailearninglab.auth.presentation;

import com.example.ailearninglab.auth.application.InvalidCredentialsException;
import com.example.ailearninglab.shared.presentation.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LoginExceptionHandler {
  /** 概要: 利用者不在・照合不一致を同じ401へ変換する。How: 例外本文を応答へ渡さず固定文言だけを返す。 */
  @ExceptionHandler(InvalidCredentialsException.class)
  public ResponseEntity<ApiError> invalidCredentials() {
    return ResponseEntity.status(401).body(ApiError.of("INVALID_CREDENTIALS"));
  }

  /** 概要: ログイン後に利用者が削除された場合は未認証へ戻す。How: 残存セッションを破棄し、固定の401を返す。 */
  @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
  public ResponseEntity<ApiError> userNotFound(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) session.invalidate();
    SecurityContextHolder.clearContext();
    return ResponseEntity.status(401).body(ApiError.of("UNAUTHENTICATED"));
  }
}
