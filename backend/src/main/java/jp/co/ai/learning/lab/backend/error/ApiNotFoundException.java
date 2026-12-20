package jp.co.ai.learning.lab.backend.error;

public class ApiNotFoundException extends RuntimeException {
  public ApiNotFoundException(String message) {
    super(message);
  }
}
