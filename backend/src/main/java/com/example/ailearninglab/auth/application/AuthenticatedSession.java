/** 概要: セッションへ保存する認証済み利用者の最小情報を表す。How: IDと時刻だけを保持し、ロール・氏名・秘密値は保存しない。 */
package com.example.ailearninglab.auth.application;

import java.time.Instant;

public record AuthenticatedSession(
    String userId, Instant authenticatedAt, Instant lastBusinessAccessAt) {
  public static final String SESSION_ATTRIBUTE = "auth.session";

  /** 概要: 業務アクセス時刻だけを更新した状態を返す。How: 認証時刻とIDは変更せず、最終業務アクセスだけを置き換える。 */
  public AuthenticatedSession withLastBusinessAccessAt(Instant instant) {
    return new AuthenticatedSession(userId, authenticatedAt, instant);
  }
}
