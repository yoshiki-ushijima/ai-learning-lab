/**
 * 概要: HTTP境界の例外を共通APIエラーへ変換する。
 * How: 入力・要求形式・内部障害を分類し、HTTP応答と障害記録を取りまとめる。
 */
package com.example.ailearninglab.shared.presentation;

import com.example.ailearninglab.shared.application.exception.InputValidationException;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/** 全APIの共通応答変換。業務固有の分類は再実装側で追加する。 */
@RestControllerAdvice
public class ApiErrorHandler {
  private final ApplicationEventLogger events;

  /**
   * 概要: ApiErrorHandlerの依存と保持状態を準備する。
   * How: 受け取った依存を保持し、処理に必要な初期状態を設定する。
   */
  public ApiErrorHandler(ApplicationEventLogger events) {
    this.events = events;
  }

  /**
   * 概要: HTTP境界の入力・要求形式エラーを変換する。
   * How: 受け取った例外を固定の共通エラー形式とHTTPステータスへ変換する。
   */
  @ExceptionHandler(InputValidationException.class)
  public ResponseEntity<ApiError> input(InputValidationException error) {
    return ResponseEntity.badRequest().body(ApiError.input(error.code(), error.field()));
  }

  /**
   * 概要: Bean Validation違反を共通応答へ変換する。
   * How: 項目違反を安全な詳細にまとめ、400応答を返す。
   */
  @ExceptionHandler({
    MethodArgumentNotValidException.class,
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class
  })
  public ResponseEntity<ApiError> validation() {
    return ResponseEntity.badRequest().body(ApiError.of("VALIDATION_ERROR"));
  }

  /**
   * 概要: HTTP境界の入力・要求形式エラーを変換する。
   * How: 受け取った例外を固定の共通エラー形式とHTTPステータスへ変換する。
   */
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ApiError> requestError(ResponseStatusException error) {
    int status = error.getStatusCode().value();
    if (status >= 500) return unexpected(error);
    return ResponseEntity.status(status).body(ApiError.requestError(status));
  }

  /**
   * 概要: 未処理例外を共通応答へ変換する。
   * How: 内部障害を一度記録し、機密情報を含めない500応答を返す。
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> unexpected(Exception error) {
    events.failure(error);
    return ResponseEntity.internalServerError().body(ApiError.internalError());
  }
}
