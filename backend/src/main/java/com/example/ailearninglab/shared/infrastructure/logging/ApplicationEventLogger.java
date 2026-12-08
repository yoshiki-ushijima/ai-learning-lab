/**
 * 概要: 固定イベントと安全な診断項目を記録する。
 * How: SLF4Jへ許可した値だけを渡し、リクエスト本文は受け取らない。
 */
package com.example.ailearninglab.shared.infrastructure.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 固定イベントと安全な診断項目をSLF4Jへ渡す。リクエスト本文は受け取らない。 */
@Component
public class ApplicationEventLogger {
  private static final Logger log = LoggerFactory.getLogger(ApplicationEventLogger.class);

  public enum Event {
    OPERATION_SUCCEEDED,
    OPERATION_REJECTED,
    LOGIN_SUCCEEDED,
    LOGIN_REJECTED,
    LOGOUT_SUCCEEDED
  }

  /**
   * 概要: 成功イベントを記録する。
   * How: 固定イベント名と安全な利用者IDをINFOで出力する。
   */
  public void success(Event event, String userId) {
    log.atInfo()
        .addKeyValue("event", event.name())
        .addKeyValue("userId", safeUserId(userId))
        .log("Application event");
  }

  /**
   * 概要: 操作の拒否を記録する。
   * How: 固定イベント名と許可した拒否コードだけをWARNで出力する。
   */
  public void rejected(Event event, String code) {
    log.atWarn()
        .addKeyValue("event", event.name())
        .addKeyValue("code", safeRejectionCode(code))
        .log("Application request rejected");
  }

  /**
   * 概要: 内部障害を記録する。
   * How: 例外本文を含めず、安全な診断情報をERRORで出力する。
   */
  public void failure(Throwable error) {
    if (log.isErrorEnabled()) {
      log.atError()
          .addKeyValue("event", "API_FAILED")
          .addKeyValue("code", "INTERNAL_ERROR")
          .addKeyValue("diagnostics", SafeExceptionDiagnostics.describe(error))
          .log("API processing failed");
    }
  }

  /**
   * 概要: 要求の完了情報を記録する。
   * How: メソッド・固定ルート・ステータス・所要時間をINFOで出力する。
   */

  /** 概要: 保存競合をINFOで記録する。How: 許可した固定コードだけを出力し入力を受け取らない。 */
  public void conflict(String code) {
    String safe =
        "REPORT_NOT_EDITABLE".equals(code) || "REPORT_DATE_DUPLICATE".equals(code)
            ? code
            : "UNAVAILABLE";
    log.atInfo()
        .addKeyValue("event", "REPORT_CONFLICT")
        .addKeyValue("code", safe)
        .log("Application conflict");
  }

  /** 概要: 要求完了を記録する。How: 既定の公開メタデータだけを出す。 */
  public void completed(String method, String route, int status, long durationMs) {
    log.atInfo()
        .addKeyValue("event", "REQUEST_COMPLETED")
        .addKeyValue("method", method)
        .addKeyValue("route", route)
        .addKeyValue("status", status)
        .addKeyValue("durationMs", durationMs)
        .log("API request completed");
  }

  /**
   * 概要: ログに出せる拒否コードを選ぶ。
   * How: 固定候補に含まれない値を安全な既定値へ置き換える。
   */
  private String safeRejectionCode(String code) {
    return "REPORT_WRITE_FORBIDDEN".equals(code)
            || "VALIDATION_ERROR".equals(code)
            || "FORBIDDEN".equals(code)
            || "INVALID_CREDENTIALS".equals(code)
            || "UNAUTHENTICATED".equals(code)
            || "SESSION_EXPIRED".equals(code)
        ? code
        : "UNAVAILABLE";
  }

  /**
   * 概要: ログに出せる利用者IDを選ぶ。
   * How: 許可する形式を確認し、未指定・不正形式を安全な値へ置き換える。
   */
  private String safeUserId(String userId) {
    return userId != null && userId.matches("[A-Za-z0-9_-]{1,80}") ? userId : "unavailable";
  }
}
