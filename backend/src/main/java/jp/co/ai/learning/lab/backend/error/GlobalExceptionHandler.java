package jp.co.ai.learning.lab.backend.error;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
/** API例外を共通エラーレスポンスへ変換します。 */
public class GlobalExceptionHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  /** リクエストボディの検証エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
    List<ApiFieldError> errors = ex.getBindingResult().getFieldErrors().stream()
        .map(this::mapFieldError)
        .collect(Collectors.toList());
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "入力内容に誤りがあります", errors));
  }

  @ExceptionHandler(BindException.class)
  /** リクエストパラメーターの検証エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleBind(BindException ex) {
    List<ApiFieldError> errors = ex.getFieldErrors().stream()
        .map(this::mapFieldError)
        .collect(Collectors.toList());
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "入力内容に誤りがあります", errors));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  /** 制約違反の検証エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
    List<ApiFieldError> errors = ex.getConstraintViolations().stream()
        .map(v -> new ApiFieldError(v.getPropertyPath().toString(), v.getMessage()))
        .collect(Collectors.toList());
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "入力内容に誤りがあります", errors));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  /** 読み取れないJSON要求を応答します。 */
  public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
    List<ApiFieldError> errors = new ArrayList<>();
    Throwable root = ex.getMostSpecificCause();
    if (root instanceof UnrecognizedPropertyException u) {
      errors.add(new ApiFieldError(u.getPropertyName(), "不明な項目は指定できません"));
    } else if (root instanceof InvalidFormatException i) {
      String field = i.getPath().isEmpty() ? "body" : i.getPath().get(i.getPath().size() - 1).getFieldName();
      errors.add(new ApiFieldError(field, "型または形式が正しくありません"));
    } else {
      errors.add(new ApiFieldError("body", "JSONのリクエスト形式が正しくありません"));
    }
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "入力内容に誤りがあります", errors));
  }

  @ExceptionHandler(ApiValidationException.class)
  /** 業務入力検証エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleValidation(ApiValidationException ex) {
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, ex.getMessage(), ex.errors()));
  }

  @ExceptionHandler(ApiConflictException.class)
  /** データ競合エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleConflict(ApiConflictException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(ApiErrorResponse.of(ApiErrorCode.CONFLICT, ex.getMessage(), List.of()));
  }

  @ExceptionHandler(ApiNotFoundException.class)
  /** 対象未存在エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleNotFound(ApiNotFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(ApiErrorResponse.of(ApiErrorCode.NOT_FOUND, ex.getMessage(), List.of()));
  }

  @ExceptionHandler(AccessDeniedException.class)
  /** 権限不足エラーを応答します。 */
  public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(ApiErrorResponse.of(ApiErrorCode.FORBIDDEN, "この操作は許可されていません", List.of()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  /** データ整合性違反を応答します。 */
  public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(ApiErrorResponse.of(ApiErrorCode.CONFLICT, "要求した状態が既存データと競合しています", List.of()));
  }

  @ExceptionHandler(Exception.class)
  /** 想定外のエラーを内部サーバーエラーとして応答します。 */
  public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(ApiErrorResponse.of(ApiErrorCode.INTERNAL_ERROR, "予期しないエラーが発生しました", List.of()));
  }

  /** Springの項目エラーをAPI項目エラーへ変換します。 */
  private ApiFieldError mapFieldError(FieldError error) {
    return new ApiFieldError(error.getField(), error.getDefaultMessage());
  }
}
