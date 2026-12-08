package com.example.ailearninglab.shared.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ailearninglab.shared.application.exception.InputValidationException.Code;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ApiErrorLoginTest {
  @ParameterizedTest
  @CsvSource({
    "LOGIN_ID_REQUIRED, ログインIDを入力してください。, loginId",
    "LOGIN_ID_TOO_LONG, ログインIDは80文字以内で入力してください。, loginId",
    "LOGIN_ID_INVALID_CHARACTERS, ログインIDが不正です, loginId",
    "PASSWORD_REQUIRED, パスワードを入力してください。, password",
    "PASSWORD_TOO_LONG, パスワードは72文字以内で入力してください。, password",
    "PASSWORD_INVALID_CHARACTERS, パスワードに改行、タブなどの制御文字は使用できません。, password"
  })
  void mapsEveryLoginCodeToTheFixedMessageAndField(Code code, String message, String field) {
    ApiError error = ApiError.input(code, field);

    assertThat(error.code()).isEqualTo(code.name());
    assertThat(error.message()).isEqualTo(message);
    assertThat(error.field()).isEqualTo(field);
    assertThat(error.details()).isEmpty();
  }

  @Test
  void refusesANonLoginCodeFromTheLoginMapper() {
    assertThatThrownBy(() -> ApiError.loginInput(Code.REPORT_BODY_INVALID, null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
