package jp.co.ai.learning.lab.backend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import jp.co.ai.learning.lab.backend.error.ApiErrorCode;
import jp.co.ai.learning.lab.backend.error.ApiErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

@Component
/** 認証・認可エラーをJSONレスポンスへ変換します。 */
public class SecurityErrorHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

  private final ObjectMapper objectMapper;

  /** SecurityErrorHandlersを初期化します。 */
  public SecurityErrorHandlers(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  /** 未認証アクセスをJSONエラーとして応答します。 */
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
      throws IOException {
    write(response, HttpStatus.UNAUTHORIZED, ApiErrorCode.AUTHENTICATION_ERROR, "認証が必要です");
  }

  @Override
  /** 認可拒否をJSONエラーとして応答します。 */
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      org.springframework.security.access.AccessDeniedException accessDeniedException)
      throws IOException {
    write(response, HttpStatus.FORBIDDEN, ApiErrorCode.FORBIDDEN, "この操作は許可されていません");
  }

  /** 指定したAPIエラーをJSONレスポンスへ書き込みます。 */
  private void write(HttpServletResponse response, HttpStatus status, ApiErrorCode code, String message)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(), ApiErrorResponse.of(code, message, List.of()));
  }
}
