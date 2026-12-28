package jp.co.ai.learning.lab.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

/** 認証・認可エラーハンドラーを検証します。 */
class SecurityErrorHandlersTest {

  /** 未認証エラーがJSONで返ることを検証します。 */
  @Test
  void commence_returnsUnauthorizedJson() throws Exception {
    SecurityErrorHandlers handlers = new SecurityErrorHandlers(JsonMapper.builder().addModule(new JavaTimeModule()).build());
    MockHttpServletResponse response = new MockHttpServletResponse();

    handlers.commence(new MockHttpServletRequest(), response, new BadCredentialsException("bad"));

    assertEquals(401, response.getStatus());
    assertTrue(response.getContentAsString().contains("AUTHENTICATION_ERROR"));
  }

  /** 認可拒否エラーがJSONで返ることを検証します。 */
  @Test
  void handle_returnsForbiddenJson() throws Exception {
    SecurityErrorHandlers handlers = new SecurityErrorHandlers(JsonMapper.builder().addModule(new JavaTimeModule()).build());
    MockHttpServletResponse response = new MockHttpServletResponse();

    handlers.handle(new MockHttpServletRequest(), response, new AccessDeniedException("forbidden"));

    assertEquals(403, response.getStatus());
    assertTrue(response.getContentAsString().contains("FORBIDDEN"));
  }
}
