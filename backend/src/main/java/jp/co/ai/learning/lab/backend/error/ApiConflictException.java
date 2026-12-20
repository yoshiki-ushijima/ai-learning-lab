package jp.co.ai.learning.lab.backend.error;

/** APIの競合状態を表す例外です。 */
public class ApiConflictException extends RuntimeException {
  /** ApiConflictExceptionを初期化します。 */
  public ApiConflictException(String message) {
    super(message);
  }
}
