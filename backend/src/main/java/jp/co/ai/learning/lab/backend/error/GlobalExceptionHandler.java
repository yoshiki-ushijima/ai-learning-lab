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
public class GlobalExceptionHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
    List<ApiFieldError> errors = ex.getBindingResult().getFieldErrors().stream()
        .map(this::mapFieldError)
        .collect(Collectors.toList());
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "Request validation failed", errors));
  }

  @ExceptionHandler(BindException.class)
  public ResponseEntity<ApiErrorResponse> handleBind(BindException ex) {
    List<ApiFieldError> errors = ex.getFieldErrors().stream()
        .map(this::mapFieldError)
        .collect(Collectors.toList());
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "Request validation failed", errors));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
    List<ApiFieldError> errors = ex.getConstraintViolations().stream()
        .map(v -> new ApiFieldError(v.getPropertyPath().toString(), v.getMessage()))
        .collect(Collectors.toList());
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "Request validation failed", errors));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
    List<ApiFieldError> errors = new ArrayList<>();
    Throwable root = ex.getMostSpecificCause();
    if (root instanceof UnrecognizedPropertyException u) {
      errors.add(new ApiFieldError(u.getPropertyName(), "Unknown property is not allowed"));
    } else if (root instanceof InvalidFormatException i) {
      String field = i.getPath().isEmpty() ? "body" : i.getPath().get(i.getPath().size() - 1).getFieldName();
      errors.add(new ApiFieldError(field, "Invalid type or format"));
    } else {
      errors.add(new ApiFieldError("body", "Invalid JSON request body"));
    }
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, "Request validation failed", errors));
  }

  @ExceptionHandler(ApiValidationException.class)
  public ResponseEntity<ApiErrorResponse> handleValidation(ApiValidationException ex) {
    return ResponseEntity.badRequest()
        .body(ApiErrorResponse.of(ApiErrorCode.VALIDATION_ERROR, ex.getMessage(), ex.errors()));
  }

  @ExceptionHandler(ApiConflictException.class)
  public ResponseEntity<ApiErrorResponse> handleConflict(ApiConflictException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(ApiErrorResponse.of(ApiErrorCode.CONFLICT, ex.getMessage(), List.of()));
  }

  @ExceptionHandler(ApiNotFoundException.class)
  public ResponseEntity<ApiErrorResponse> handleNotFound(ApiNotFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(ApiErrorResponse.of(ApiErrorCode.NOT_FOUND, ex.getMessage(), List.of()));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(ApiErrorResponse.of(ApiErrorCode.FORBIDDEN, "Operation is not permitted", List.of()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(ApiErrorResponse.of(ApiErrorCode.CONFLICT, "The requested state conflicts with existing data", List.of()));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(ApiErrorResponse.of(ApiErrorCode.INTERNAL_ERROR, "Unexpected error occurred", List.of()));
  }

  private ApiFieldError mapFieldError(FieldError error) {
    return new ApiFieldError(error.getField(), error.getDefaultMessage());
  }
}
