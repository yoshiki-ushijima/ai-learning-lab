/**
 * 概要: API要求の識別子と完了イベントを管理する。
 * How: サーバー生成IDをMDCへ設定し、安全なルート・結果を記録して最後に除去する。
 */
package com.example.ailearninglab.shared.infrastructure.logging;

import com.example.ailearninglab.shared.presentation.ApiError;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

/** Securityフィルターより先に識別子を付与し、応答結果を1回記録する。 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLogFilter extends OncePerRequestFilter {
  public static final String HEADER = "X-Request-ID";
  private final ApplicationEventLogger events;
  private final ObjectMapper mapper;
  private final Optional<Tracer> tracer;

  /**
   * 概要: RequestLogFilterの依存と保持状態を準備する。
   * How: 受け取った依存を保持し、処理に必要な初期状態を設定する。
   */
  public RequestLogFilter(
      ApplicationEventLogger events, ObjectMapper mapper, Optional<Tracer> tracer) {
    this.events = events;
    this.mapper = mapper;
    this.tracer = tracer;
  }

  /**
   * 概要: このフィルターの対象外要求を判定する。
   * How: 要求パスと除外対象を比較する。
   */
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !path(request).startsWith("/api/");
  }

  /**
   * 概要: 要求を処理し、前後のフィルター処理を実行する。
   * How: 条件判定後に後続チェーンを呼び、結果に応じた状態更新または記録を行う。
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String requestId = UUID.randomUUID().toString();
    MDC.put("requestId", requestId);
    response.setHeader(HEADER, requestId);
    Span span = tracer.map(Tracer::currentSpan).orElse(null);
    if (span != null && isUsable(span.context().traceId())) {
      MDC.put("traceId", span.context().traceId());
      MDC.put("spanId", span.context().spanId());
      response.setHeader("X-Trace-ID", span.context().traceId());
    }
    long start = System.nanoTime();
    try {
      chain.doFilter(request, response);
    } catch (ServletException | IOException | RuntimeException error) {
      events.failure(error);
      if (!response.isCommitted()) {
        response.resetBuffer();
        ApiError.write(response, mapper, 500, ApiError.internalError());
      }
    } finally {
      try {
        events.completed(
            safeMethod(request),
            route(request),
            response.getStatus(),
            (System.nanoTime() - start) / 1_000_000);
      } finally {
        MDC.remove("traceId");
        MDC.remove("spanId");
        MDC.remove("requestId");
      }
    }
  }

  /** trace-idが全ゼロの無効値をログ・応答へ出さない。 */
  private static boolean isUsable(String traceId) {
    return traceId != null
        && !traceId.isBlank()
        && !traceId.chars().allMatch(value -> value == '0');
  }

  /**
   * 概要: ログ用のHTTPメソッドを取得する。
   * How: 固定候補との照合で要求由来の任意文字列を出力対象から外す。
   */
  private String safeMethod(HttpServletRequest request) {
    String method = request.getMethod();
    return method.matches("[A-Z]{1,12}") ? method : "OTHER";
  }

  /**
   * 概要: ログ用の固定ルートを取得する。
   * How: ハンドラーのマッチ済みルートを使用し、未解決時は安全な既定値にする。
   */
  private String route(HttpServletRequest request) {
    Object matched = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
    if (matched instanceof String pattern) return pattern;
    return "UNMAPPED";
  }

  /**
   * 概要: コンテキストパスを除いた要求パスを取得する。
   * How: Servletパスを優先し、空の場合は要求URIからコンテキスト部分を除く。
   */
  private String path(HttpServletRequest request) {
    return request.getRequestURI().substring(request.getContextPath().length());
  }
}
