package jp.co.ai.learning.lab.backend.error;

import java.time.OffsetDateTime;
import java.util.List;

public record ApiErrorResponse(
    ApiErrorCode code,
    String message,
    List<ApiFieldError> errors,
    OffsetDateTime timestamp) {

  public static ApiErrorResponse of(ApiErrorCode code, String message, List<ApiFieldError> errors) {
    return new ApiErrorResponse(code, message, errors, OffsetDateTime.now());
  }
}
