package jp.co.ai.learning.lab.backend.error;

import java.time.OffsetDateTime;
import java.util.List;

/** APIエラーのレスポンス内容を表します。 */
public record ApiErrorResponse(
    ApiErrorCode code,
    String message,
    List<ApiFieldError> errors,
    OffsetDateTime timestamp) {

  /** 指定値からAPIエラー応答を生成します。 */
  public static ApiErrorResponse of(ApiErrorCode code, String message, List<ApiFieldError> errors) {
    return new ApiErrorResponse(code, message, errors, OffsetDateTime.now());
  }
}
