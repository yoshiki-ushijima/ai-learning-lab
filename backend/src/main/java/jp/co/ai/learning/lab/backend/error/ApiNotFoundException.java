package jp.co.ai.learning.lab.backend.error;

/** APIで対象が見つからない状態を表す例外です。 */
public class ApiNotFoundException extends RuntimeException {
  /** ApiNotFoundExceptionを初期化します。 */
  public ApiNotFoundException(String message) {
    super(message);
  }
}
