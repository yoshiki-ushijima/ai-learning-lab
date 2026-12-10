/**
 * 概要: 要求ログの識別子・経路・障害時の後始末を確認する。
 * What: 要求ID、秘密値非出力、重複記録防止、MDC除去を検証する。
 */
package com.example.ailearninglab.shared.infrastructure.logging;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.ailearninglab.shared.presentation.ApiErrorHandler;
import io.micrometer.tracing.test.simple.SimpleTracer;
import jakarta.servlet.ServletException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

class RequestLogFilterTest {
  private final ApplicationEventLogger events = mock(ApplicationEventLogger.class);
  private final SimpleTracer tracer = new SimpleTracer();
  private final RequestLogFilter filter =
      new RequestLogFilter(events, new ObjectMapper(), Optional.of(tracer));

  /**
   * 概要: ログ・要求の試験状態を初期化する。
   * What: モックやMDCなどの状態をケース間で持ち越さない。
   */
  @AfterEach
  void clear() {
    MDC.clear();
  }

  /**
   * 概要: 要求IDのライフサイクルを確認する。
   * What: サーバーが生成して完了時にMDCから除去し、機密値を記録しない。
   */
  @Test
  void idIsServerGeneratedAndClearedAndSecretsAreNotLogged() throws Exception {
    var request = new MockHttpServletRequest("POST", "/api/example");
    request.addHeader("X-Request-ID", "untrusted-secret");
    request.setQueryString("password=secret");
    request.setContent("password=secret".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    var response = new MockHttpServletResponse();
    filter.doFilter(
        request,
        response,
        (req, res) -> {
          assertEquals(response.getHeader("X-Request-ID"), MDC.get("requestId"));
          assertDoesNotThrow(() -> UUID.fromString(MDC.get("requestId")));
          response.setStatus(401);
        });
    assertNull(MDC.get("requestId"));
    verify(events).completed(eq("POST"), eq("UNMAPPED"), eq(401), anyLong());
    verifyNoMoreInteractions(events);
  }

  /**
   * 概要: 現在のtraceをログ・応答へ相関させる。
   * What: traceId/spanIdをMDCと応答ヘッダーへ出し、完了後に除去する。
   */
  @Test
  void currentTraceIsExposedAndCleared() throws Exception {
    var span = tracer.nextSpan().name("request").start();
    try (var ignored = tracer.withSpan(span)) {
      var response = new MockHttpServletResponse();
      filter.doFilter(
          new MockHttpServletRequest("GET", "/api/example"),
          response,
          (req, res) -> {
            assertEquals(span.context().traceId(), response.getHeader("X-Trace-ID"));
            assertEquals(span.context().traceId(), MDC.get("traceId"));
            assertEquals(span.context().spanId(), MDC.get("spanId"));
          });
      assertEquals(span.context().traceId(), response.getHeader("X-Trace-ID"));
      assertNull(MDC.get("traceId"));
      assertNull(MDC.get("spanId"));
    } finally {
      span.end();
    }
  }

  /**
   * 概要: ログのルート表現を確認する。
   * What: パス変数を固定ルートで隠し、コンテキストパスを適切に扱う。
   */
  @Test
  void matchedRouteHidesPathVariablesAndContextPathIsHandled() throws Exception {
    var request = new MockHttpServletRequest("GET", "/daily/api/items/secret-id");
    request.setContextPath("/daily");
    request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/items/{id}");
    filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {});
    verify(events).completed(eq("GET"), eq("/api/items/{id}"), eq(200), anyLong());
  }

  /**
   * 概要: 未知の要求情報のログを確認する。
   * What: 未解決パスや不正メソッドを生の文字列で出力しない。
   */
  @Test
  void unmatchedPathAndInvalidMethodAreNotEchoed() throws Exception {
    var request = new MockHttpServletRequest("SECRET\n", "/api/secret-id");
    filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {});
    verify(events).completed(eq("OTHER"), eq("UNMAPPED"), eq(200), anyLong());
  }

  /**
   * 概要: フィルター障害時の後始末を確認する。
   * What: 安全な500応答を返し、MDCを除去する。
   */
  @Test
  void filterFailureGetsSafe500AndMdcIsCleared() throws Exception {
    var request = new MockHttpServletRequest("GET", "/api/example");
    var response = new MockHttpServletResponse();
    var error = new ServletException("secret");
    filter.doFilter(
        request,
        response,
        (req, res) -> {
          throw error;
        });
    assertEquals(500, response.getStatus());
    assertEquals(
        new ObjectMapper()
            .writeValueAsString(
                new ApiErrorHandler(mock(ApplicationEventLogger.class))
                    .unexpected(new RuntimeException("secret"))
                    .getBody()),
        response.getContentAsString());
    assertTrue(response.getContentAsString().contains("INTERNAL_ERROR"));
    assertFalse(response.getContentAsString().contains("secret"));
    assertNull(MDC.get("requestId"));
    verify(events).failure(error);
    verify(events).completed(eq("GET"), eq("UNMAPPED"), eq(500), anyLong());
  }

  /**
   * 概要: 障害ログの重複を確認する。
   * What: 上位で記録済みの障害をフィルターが再記録しない。
   */
  @Test
  void handledFailureIsNotLoggedTwiceByFilter() throws Exception {
    var request = new MockHttpServletRequest("GET", "/api/example");
    request.addHeader("Cookie", "session-secret");
    request.addHeader("X-CSRF-TOKEN", "csrf-secret");
    var response = new MockHttpServletResponse();
    var error = new IllegalStateException("password-secret");
    filter.doFilter(
        request,
        response,
        (req, res) -> {
          var result = new ApiErrorHandler(events).unexpected(error);
          response.setStatus(result.getStatusCode().value());
        });
    verify(events, times(1)).failure(error);
    verify(events, times(1)).completed(eq("GET"), eq("UNMAPPED"), eq(500), anyLong());
    verifyNoMoreInteractions(events);
    assertNull(MDC.get("requestId"));
  }

  /**
   * 概要: 完了記録の障害を確認する。
   * What: 完了ログが失敗しても要求IDをMDCから除去する。
   */
  @Test
  void completionFailureStillClearsMdc() {
    doThrow(new IllegalStateException("logger failure"))
        .when(events)
        .completed(anyString(), anyString(), anyInt(), anyLong());
    assertThrows(
        IllegalStateException.class,
        () ->
            filter.doFilter(
                new MockHttpServletRequest("GET", "/api/example"),
                new MockHttpServletResponse(),
                (req, res) -> {}));
    assertNull(MDC.get("requestId"));
  }

  /**
   * 概要: API以外の要求ログを確認する。
   * What: 対象外の要求でイベント記録を行わない。
   */
  @Test
  void nonApiRequestIsNotRecorded() throws Exception {
    var response = new MockHttpServletResponse();
    filter.doFilter(
        new MockHttpServletRequest("GET", "/actuator/health"), response, (req, res) -> {});
    verifyNoInteractions(events);
    assertNull(response.getHeader("X-Request-ID"));
  }
}
