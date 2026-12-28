package jp.co.ai.learning.lab.backend.error;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;

/** グローバル例外ハンドラーの応答変換を検証します。 */
class GlobalExceptionHandlerTest {

  /** 業務バリデーション例外を400へ変換することを検証します。 */
  @Test
  void handleValidation_returnsBadRequest() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();
    ApiValidationException ex = new ApiValidationException("入力エラー", List.of(new ApiFieldError("field", "msg")));

    var response = handler.handleValidation(ex);

    assertEquals(400, response.getStatusCode().value());
    assertEquals(ApiErrorCode.VALIDATION_ERROR, response.getBody().code());
    assertEquals("field", response.getBody().errors().getFirst().field());
  }

  /** データ競合例外を409へ変換することを検証します。 */
  @Test
  void handleConflict_returnsConflict() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    var response = handler.handleConflict(new ApiConflictException("conflict"));

    assertEquals(409, response.getStatusCode().value());
    assertEquals(ApiErrorCode.CONFLICT, response.getBody().code());
  }

  /** 権限不足例外を403へ変換することを検証します。 */
  @Test
  void handleAccessDenied_returnsForbidden() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    var response = handler.handleAccessDenied(new AccessDeniedException("forbidden"));

    assertEquals(403, response.getStatusCode().value());
    assertEquals(ApiErrorCode.FORBIDDEN, response.getBody().code());
  }

  /** 不正JSON例外を400へ変換することを検証します。 */
  @Test
  void handleUnreadable_returnsValidationError() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    var response = handler.handleUnreadable(new HttpMessageNotReadableException("bad json"));

    assertEquals(400, response.getStatusCode().value());
    assertEquals("body", response.getBody().errors().getFirst().field());
  }

  /** データ整合性違反を409へ変換することを検証します。 */
  @Test
  void handleDataIntegrityViolation_returnsConflict() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    var response = handler.handleDataIntegrityViolation(new DataIntegrityViolationException("duplicate"));

    assertEquals(409, response.getStatusCode().value());
    assertEquals(ApiErrorCode.CONFLICT, response.getBody().code());
  }

  /** 想定外例外を500へ変換することを検証します。 */
  @Test
  void handleUnexpected_returnsInternalError() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    var response = handler.handleUnexpected(new RuntimeException("unexpected"));

    assertEquals(500, response.getStatusCode().value());
    assertEquals(ApiErrorCode.INTERNAL_ERROR, response.getBody().code());
  }
}
