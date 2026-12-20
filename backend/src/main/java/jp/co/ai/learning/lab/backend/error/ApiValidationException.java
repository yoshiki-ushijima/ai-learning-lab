package jp.co.ai.learning.lab.backend.error;

import java.util.List;

public class ApiValidationException extends RuntimeException {

  private final List<ApiFieldError> errors;

  public ApiValidationException(String message, List<ApiFieldError> errors) {
    super(message);
    this.errors = List.copyOf(errors);
  }

  public List<ApiFieldError> errors() {
    return errors;
  }
}
