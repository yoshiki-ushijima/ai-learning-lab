package jp.co.ai.learning.lab.backend.error;

public class ApiConflictException extends RuntimeException {
  public ApiConflictException(String message) {
    super(message);
  }
}
