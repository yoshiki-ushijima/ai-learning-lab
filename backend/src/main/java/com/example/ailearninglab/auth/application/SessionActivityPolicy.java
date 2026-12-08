/** 概要: 30分のセッション期限と延長対象を純粋な規則として判定する。How: 時計を外から受け取り、認証APIを延長対象から除外する。 */
package com.example.ailearninglab.auth.application;

import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class SessionActivityPolicy {
  public static final Duration TIMEOUT = Duration.ofMinutes(30);

  /** 概要: 最終業務アクセスから30分以上かを判定する。How: ちょうど30分も期限切れとして扱う。 */
  public boolean isExpired(Instant lastBusinessAccessAt, Instant now) {
    return !now.isBefore(lastBusinessAccessAt.plus(TIMEOUT));
  }

  /** 概要: 成功した認証済み業務APIか判定する。How: /api/auth/** を除外し、4xx未満だけを延長対象にする。 */
  public boolean extendsSession(String path, int status) {
    return status < 400 && path.startsWith("/api/") && !path.startsWith("/api/auth/");
  }
}
