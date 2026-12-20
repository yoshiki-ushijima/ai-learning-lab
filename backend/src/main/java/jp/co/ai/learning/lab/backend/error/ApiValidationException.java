package jp.co.ai.learning.lab.backend.error;

import java.util.List;

/** 入力検証エラーを保持する例外です。 */
public class ApiValidationException extends RuntimeException {

  private final List<ApiFieldError> errors;

  /** ApiValidationExceptionを初期化します。 */
  public ApiValidationException(String message, List<ApiFieldError> errors) {
    super(message);
    this.errors = List.copyOf(errors);
  }

  /** 入力検証エラーの一覧を返します。 */
  public List<ApiFieldError> errors() {
    return errors;
  }
}
