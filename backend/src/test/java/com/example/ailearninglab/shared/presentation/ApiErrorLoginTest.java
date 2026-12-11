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

  /** 概要: 日報コードの文言解決を確認する。What: ログイン経路を経ても日報辞書の固定文言を返す。 */
  @ParameterizedTest
  @CsvSource({
    "REPORT_TIME_REQUIRED, endTime, 勤務終了時刻を入力してください。",
    "REPORT_REMARKS_TOO_LONG, remarks, 備考は1000文字以内で入力してください。"
  })
  void resolvesReportCodesThroughTheFixedDictionary(Code code, String field, String message) {
    assertThat(ApiError.input(code, field).message()).isEqualTo(message);
  }

  /** 概要: 日報区分の全コードを確認する。What: 固定辞書の全コードが例外なく応答へ変換される。 */
  @Test
  void resolvesEveryReportCodeWithoutAFallback() {
    for (Code code : Code.values()) {
      String name = code.name();
      if (!name.startsWith("REPORT_")) continue;
      ApiError error = ApiError.input(code, "example");
      assertThat(error.code()).isEqualTo(name);
      assertThat(error.message()).isNotBlank();
      assertThat(error.details()).isEmpty();
    }
  }

  @Test
  void refusesANonLoginCodeFromTheLoginMapper() {
    assertThatThrownBy(() -> ApiError.loginInput(Code.REPORT_BODY_INVALID, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** 概要: 共通入力の分類を確認する。What: ログイン以外の固定コードは共通辞書の文言を返す。 */
  @ParameterizedTest
  @CsvSource({
    "SEARCH_QUERY_INVALID, 検索条件を確認してください。, query",
    "SEARCH_DATE_PAIR, 開始日と終了日は両方指定してください。, fromDate",
    "SEARCH_DATE_FORMAT, 日付はyyyy-MM-dd形式の正しい日付を指定してください。, fromDate",
    "SEARCH_DATE_ORDER, 終了日は開始日以降を指定してください。, fromDate",
    "SEARCH_DATE_RANGE, 検索期間は開始日と終了日を含めて366日以内にしてください。, toDate"
  })
  void mapsEveryCommonSearchCodeToTheFixedMessage(Code code, String message, String field) {
    ApiError error = ApiError.input(code, field);

    assertThat(error.code()).isEqualTo(code.name());
    assertThat(error.message()).isEqualTo(message);
    assertThat(error.field()).isEqualTo(field);
    assertThat(error.details()).isEmpty();
  }
}
