/**
 * 概要: 共通イベントログの内容と安全性を確認する。
 * What: ログレベル・固定項目・診断上限と例外本文を読まないことを検証する。
 */
package com.example.ailearninglab.shared.infrastructure.logging;

import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

class ApplicationEventLoggerTest {
  private final Logger logger = (Logger) LoggerFactory.getLogger(ApplicationEventLogger.class);
  private final ListAppender<ILoggingEvent> capture = new ListAppender<>();
  private final ApplicationEventLogger events = new ApplicationEventLogger();
  private Level previous;

  /** 概要: 日報の競合ログを安全記録する。What: 許可2コードはINFO、未知値/NULLはUNAVAILABLEへ変換する。 */
  @Test
  void reportConflictAllowsOnlyFixedCodes() {
    events.conflict("REPORT_NOT_EDITABLE");
    events.conflict("REPORT_DATE_DUPLICATE");
    events.conflict("secret SQL");
    events.conflict(null);
    assertEquals(4, capture.list.size());
    assertEquals(
        List.of("REPORT_NOT_EDITABLE", "REPORT_DATE_DUPLICATE", "UNAVAILABLE", "UNAVAILABLE"),
        capture.list.stream()
            .map(
                e ->
                    e.getKeyValuePairs().stream()
                        .filter(p -> p.key.equals("code"))
                        .findFirst()
                        .orElseThrow()
                        .value)
            .toList());
    for (var e : capture.list) {
      assertEquals(Level.INFO, e.getLevel());
      assertNull(e.getThrowableProxy());
      assertFalse(e.getKeyValuePairs().toString().contains("secret"));
    }
  }

  /**
   * 概要: ログ検証の記録先を準備する。
   * What: 試験中のイベントだけを収集できるAppenderとレベルを設定する。
   */
  @BeforeEach
  void start() {
    previous = logger.getLevel();
    logger.setLevel(Level.INFO);
    capture.start();
    logger.addAppender(capture);
  }

  /**
   * 概要: ログ検証の設定を後始末する。
   * What: Appenderとログレベルを戻し、後続ケースへの影響を防ぐ。
   */
  @AfterEach
  void stop() {
    logger.detachAppender(capture);
    capture.stop();
    logger.setLevel(previous);
    MDC.clear();
  }

  /**
   * 概要: 例外診断の機密保護を確認する。
   * What: 型と位置を記録し、例外本文やThrowable自体をログへ渡さない。
   */
  @Test
  void errorContainsPositionAndCauseTypeButNoMessagesOrThrowable() {
    MDC.put("requestId", "test-request");
    var error =
        new IllegalStateException(
            "password=secret", new IllegalArgumentException("SQL bind secret"));
    error.addSuppressed(new RuntimeException("csrf-token secret"));
    events.failure(error);
    var entry = capture.list.getFirst();
    assertEquals(Level.ERROR, entry.getLevel());
    assertEquals("test-request", entry.getMDCPropertyMap().get("requestId"));
    assertNull(entry.getThrowableProxy());
    String values = entry.getKeyValuePairs().toString();
    assertTrue(values.contains("ApplicationEventLoggerTest"));
    assertTrue(values.contains("IllegalArgumentException"));
    assertFalse(values.contains("secret"));
    assertFalse(entry.getFormattedMessage().contains("secret"));
  }

  /**
   * 概要: イベントとログレベルを確認する。
   * What: 固定イベントを適切なレベルで記録し、安全な利用者IDだけを含める。
   */
  @Test
  void fixedEventsAndLevelsIncludeOnlySafeUserId() {
    events.success(ApplicationEventLogger.Event.OPERATION_SUCCEEDED, "U001");
    events.success(ApplicationEventLogger.Event.OPERATION_SUCCEEDED, "bad\nsecret");
    events.success(ApplicationEventLogger.Event.OPERATION_SUCCEEDED, null);
    events.rejected(ApplicationEventLogger.Event.OPERATION_REJECTED, "VALIDATION_ERROR");
    events.rejected(ApplicationEventLogger.Event.OPERATION_REJECTED, "FORBIDDEN");
    events.completed("POST", "/api/example", 401, 2);
    assertEquals(
        List.of(Level.INFO, Level.INFO, Level.INFO, Level.WARN, Level.WARN, Level.INFO),
        capture.list.stream().map(ILoggingEvent::getLevel).toList());
    assertTrue(capture.list.getFirst().getKeyValuePairs().toString().contains("U001"));
    assertFalse(capture.list.get(1).getKeyValuePairs().toString().contains("secret"));
  }

  /**
   * 概要: 記録を無効にした場合の扱いを確認する。
   * What: イベント種別ごとに有効なログレベルだけを記録する。
   */
  @Test
  void disabledLevelsRecordNothing() {
    logger.setLevel(Level.WARN);
    events.success(ApplicationEventLogger.Event.OPERATION_SUCCEEDED, "U001");
    events.completed("GET", "/api/example", 200, 1);
    events.conflict("REPORT_NOT_EDITABLE");
    assertTrue(capture.list.isEmpty());
    events.rejected(ApplicationEventLogger.Event.OPERATION_REJECTED, "FORBIDDEN");
    assertEquals(1, capture.list.size());
    assertEquals(Level.WARN, capture.list.getFirst().getLevel());
  }

  /**
   * 概要: 拒否コードの許可範囲を確認する。
   * What: 既知の固定コードだけを出力し、未認証の拒否も許可する。
   */
  @Test
  void everyAllowedRejectionCodeIsPreserved() {
    for (String code :
        List.of(
            "REPORT_WRITE_FORBIDDEN",
            "VALIDATION_ERROR",
            "FORBIDDEN",
            "INVALID_CREDENTIALS",
            "UNAUTHENTICATED",
            "SESSION_EXPIRED")) {
      events.rejected(ApplicationEventLogger.Event.OPERATION_REJECTED, code);
    }
    assertEquals(
        List.of(
            "REPORT_WRITE_FORBIDDEN",
            "VALIDATION_ERROR",
            "FORBIDDEN",
            "INVALID_CREDENTIALS",
            "UNAUTHENTICATED",
            "SESSION_EXPIRED"),
        capture.list.stream()
            .map(
                e ->
                    e.getKeyValuePairs().stream()
                        .filter(p -> p.key.equals("code"))
                        .findFirst()
                        .orElseThrow()
                        .value)
            .toList());
  }

  /**
   * 概要: ログの拒否コードを確認する。
   * What: 未知の入力コードをそのままログへ出さない。
   */
  @Test
  void rejectionCodeNeverEchoesUnknownInput() {
    events.rejected(
        ApplicationEventLogger.Event.OPERATION_REJECTED, "password=secret SQL SELECT *");
    events.rejected(ApplicationEventLogger.Event.OPERATION_REJECTED, null);
    assertEquals(2, capture.list.size());
    for (var entry : capture.list) {
      assertEquals(
          java.util.Set.of("event", "code"),
          entry.getKeyValuePairs().stream()
              .map(pair -> pair.key)
              .collect(java.util.stream.Collectors.toSet()));
      assertTrue(entry.getKeyValuePairs().toString().contains("UNAVAILABLE"));
      assertFalse(entry.getKeyValuePairs().toString().contains("secret"));
      assertNull(entry.getThrowableProxy());
    }
  }

  /**
   * 概要: 障害ログの読み取りと件数を確認する。
   * What: 例外本文を読まず一件の障害イベントを記録する。
   */
  @Test
  void failureDoesNotReadExceptionTextAndRecordsOneEvent() {
    var error = new TextMustNotBeRead();
    error.initCause(
        new java.sql.SQLException("SELECT password FROM users WHERE password='secret'"));
    error.addSuppressed(new IllegalStateException("Cookie=session-secret"));
    events.failure(error);
    assertEquals(1, capture.list.size());
    var entry = capture.list.getFirst();
    assertNull(entry.getThrowableProxy());
    assertEquals(
        java.util.Set.of("event", "code", "diagnostics"),
        entry.getKeyValuePairs().stream()
            .map(pair -> pair.key)
            .collect(java.util.stream.Collectors.toSet()));
    assertTrue(entry.getKeyValuePairs().toString().contains("java.sql.SQLException"));
    for (String secret : List.of("SELECT", "password", "session-secret", "Cookie")) {
      assertFalse(entry.getKeyValuePairs().toString().contains(secret));
      assertFalse(entry.getFormattedMessage().contains(secret));
    }
  }

  private static final class TextMustNotBeRead extends RuntimeException {
    /**
     * 概要: 例外本文へのアクセスを検知する。
     * What: ログ処理が例外本文を読んだ場合に試験を失敗させる。
     */
    @Override
    public String getMessage() {
      throw new AssertionError("Exception text must not be read");
    }

    /**
     * 概要: ローカライズされた例外本文へのアクセスを検知する。
     * What: 診断処理が秘密を含む本文を読まないことを確認する。
     */
    @Override
    public String getLocalizedMessage() {
      throw new AssertionError("Exception text must not be read");
    }

    /**
     * 概要: 試験データの安全な文字列表現を返す。
     * What: パスワードや内部本文を試験名・診断へ出力しない。
     */
    @Override
    public String toString() {
      throw new AssertionError("Exception text must not be read");
    }
  }

  /**
   * 概要: 無効なログレベルでの診断を確認する。
   * What: ERROR無効時に診断情報を読まない。
   */
  @Test
  void disabledErrorDoesNotReadDiagnostics() {
    logger.setLevel(Level.OFF);
    events.failure(null);
    assertTrue(capture.list.isEmpty());
  }

  /**
   * 概要: 診断情報の上限を確認する。
   * What: 原因の循環や長いスタックでも有限長で終了する。
   */
  @Test
  void diagnosticsBoundCauseCyclesAndStackLength() {
    var first = new RuntimeException("secret");
    var second = new RuntimeException("secret");
    first.initCause(second);
    second.initCause(first);
    var frames = new StackTraceElement[30];
    java.util.Arrays.fill(frames, new StackTraceElement("Example", "method", "Example.java", 3));
    first.setStackTrace(frames);
    second.setStackTrace(frames);
    assertEquals(105, SafeExceptionDiagnostics.describe(first).size());
    assertTrue(SafeExceptionDiagnostics.describe(null).isEmpty());
  }
}
