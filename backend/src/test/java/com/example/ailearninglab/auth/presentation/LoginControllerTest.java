/**
 * 概要: ログインAPIのHTTP契約（200/400/401/500）とJSONの厳格さを固定する。
 * How: 実DBを使わず、Controller・例外変換・Jackson設定をStandalone MockMvcで組み合わせる。
 */
package com.example.ailearninglab.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.ailearninglab.auth.application.CurrentUser;
import com.example.ailearninglab.auth.application.InvalidCredentialsException;
import com.example.ailearninglab.auth.application.LoginService;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import com.example.ailearninglab.shared.presentation.ApiErrorHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class LoginControllerTest {
  @Mock private LoginService loginService;
  @Mock private ApplicationEventLogger events;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    JsonMapper mapper =
        JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .build();
    mockMvc =
        MockMvcBuilders.standaloneSetup(new LoginController(loginService))
            .setControllerAdvice(new LoginExceptionHandler(), new ApiErrorHandler(events))
            .setMessageConverters(new JacksonJsonHttpMessageConverter(mapper))
            .build();
  }

  @Test
  void returnsOnlyTheAuthenticatedUserContract() throws Exception {
    when(loginService.login(any(), any(), any(), any()))
        .thenReturn(new CurrentUser("U0001", "EMPLOYEE", "山田 太郎"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"employee001\",\"password\":\"secret\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value("U0001"))
        .andExpect(jsonPath("$.userRole").value("EMPLOYEE"))
        .andExpect(jsonPath("$.userName").value("山田 太郎"))
        .andExpect(jsonPath("$.password").doesNotExist())
        .andExpect(jsonPath("$.authenticatedAt").doesNotExist());
  }

  @Test
  void returnsFieldErrorForMissingLoginId() throws Exception {
    when(loginService.login(any(), any(), any(), any()))
        .thenThrow(
            new com.example.ailearninglab.shared.application.exception.InputValidationException(
                com.example.ailearninglab.shared.application.exception.InputValidationException.Code
                    .LOGIN_ID_REQUIRED,
                "loginId"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"secret\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LOGIN_ID_REQUIRED"))
        .andExpect(jsonPath("$.field").value("loginId"))
        .andExpect(jsonPath("$.message").value("ログインIDを入力してください。"));
  }

  @Test
  void returnsInvalidCredentialsWithoutSessionCookie() throws Exception {
    when(loginService.login(any(), any(), any(), any()))
        .thenThrow(new InvalidCredentialsException());

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"employee001\",\"password\":\"wrong\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
        .andExpect(jsonPath("$.message").value("ログインIDまたはパスワードが正しくありません。"))
        .andExpect(result -> assertThat(result.getResponse().getHeader("Set-Cookie")).isNull());
  }

  @Test
  void rejectsUnknownJsonField() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"loginId\":\"employee001\",\"password\":\"secret\",\"role\":\"ADMIN\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.field").doesNotExist());
  }

  @Test
  void rejectsNumericOrBooleanJsonTypesInsteadOfCoercing() throws Exception {
    for (String body :
        new String[] {
          "{\"loginId\":1,\"password\":\"x\"}",
          "{\"loginId\":\"x\",\"password\":true}",
          "{\"loginId\":[\"x\"],\"password\":\"x\"}",
          "{\"loginId\":{\"v\":\"x\"},\"password\":\"x\"}"
        }) {
      mockMvc
          .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
  }

  @Test
  void hidesUnexpectedFailureBehindTheCommonInternalError() throws Exception {
    when(loginService.login(any(), any(), any(), any()))
        .thenThrow(new IllegalStateException("DATABASE_DETAIL_MUST_NOT_LEAK"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"employee001\",\"password\":\"secret\"}"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.message").value("処理に失敗しました。時間をおいて再度お試しください。"))
        .andExpect(
            jsonPath("$.message")
                .value(org.hamcrest.Matchers.not("DATABASE_DETAIL_MUST_NOT_LEAK")));
  }
}
