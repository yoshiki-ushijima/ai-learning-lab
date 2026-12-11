/**
 * 概要: 共通エラー応答と業務非依存の入力例外を確認する。
 * What: 項目・コード・HTTP状態・機密非公開と一回の障害記録を検証する。
 */
package com.example.ailearninglab.shared.presentation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.ailearninglab.shared.application.exception.InputValidationException;
import com.example.ailearninglab.shared.infrastructure.logging.ApplicationEventLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ApiErrorHandlerTest {
  private final ApplicationEventLogger events = mock(ApplicationEventLogger.class);
  private final ApiErrorHandler handler = new ApiErrorHandler(events);

  /** 概要: 日報入力の固定文言を確認する。What: 共通Handlerが設計Codeとfieldを維持する。 */
  @ParameterizedTest
  @CsvSource({
    "REPORT_BODY_INVALID,入力内容の形式が不正です。",
    "REPORT_DATE_REQUIRED,日付を入力してください。",
    "REPORT_DATE_INVALID,日付が不正です。",
    "REPORT_HOLIDAY_INVALID,有効な休日区分を選択してください。",
    "REPORT_TIME_INVALID,勤務時刻が不正です。",
    "REPORT_TIME_ORDER,勤務終了時刻は勤務開始時刻より後にしてください。",
    "REPORT_TIME_FORBIDDEN,この休日区分では勤務時刻を登録できません。",
    "REPORT_REMARKS_TOO_LONG,備考は1000文字以内で入力してください。",
    "REPORT_ITEMS_REQUIRED,作業明細を1件以上入力してください。",
    "REPORT_ITEMS_FORBIDDEN,この休日区分では作業明細を登録できません。",
    "REPORT_PROJECT_INVALID,有効な案件を選択してください。",
    "REPORT_CATEGORY_INVALID,有効な作業分類を選択してください。",
    "REPORT_MINUTES_INVALID,作業時間は1分以上の整数で入力してください。",
    "REPORT_TOTAL_MISMATCH,作業時間合計が実勤務時間と一致していません。",
    "REPORT_RULE_UNAVAILABLE,勤務設定を確認してください。"
  })
  void reportInputMessages(String code, String message) {
    var response =
        handler.input(
            new InputValidationException(
                InputValidationException.Code.valueOf(code), "fixedField"));
    assertEquals(400, response.getStatusCode().value());
    assertEquals(
        new ApiError(code, message, java.util.List.of(), "fixedField"), response.getBody());
    verifyNoInteractions(events);
  }

  /** 概要: 時刻必須の対象を区別する。What: 開始・終了の固定文言を取り違えない。 */
  @Test
  void requiredTimeNamesItsField() {
    assertEquals(
        "勤務開始時刻を入力してください。",
        ApiError.input(InputValidationException.Code.REPORT_TIME_REQUIRED, "startTime").message());
    assertEquals(
        "勤務終了時刻を入力してください。",
        ApiError.input(InputValidationException.Code.REPORT_TIME_REQUIRED, "endTime").message());
  }

  /** 入力例外は項目と分類だけを保持し、入力値を応答しない。 */
  @Test
  void inputViolationCarriesGenericCodeAndField() {
    var error = new InputValidationException(InputValidationException.Code.REQUIRED, "example");
    var response = handler.input(error);
    assertEquals(400, response.getStatusCode().value());
    assertEquals("REQUIRED", response.getBody().code());
    assertEquals("example", response.getBody().field());
    assertEquals("必須項目を入力してください。", response.getBody().message());
    verifyNoInteractions(events);
  }

  /** HTTPエラーを業務名や例外本文を含まない安全な応答へ変換する。 */
  @ParameterizedTest
  @CsvSource({
    "400,入力値または検索条件を確認してください。",
    "401,認証が必要です。",
    "403,操作を許可できません。画面を再読み込みして再度お試しください。",
    "418,リクエストを処理できません。",
    "404,対象が見つかりません。",
    "409,対象の状態が変更されています。画面を再読み込みしてください。"
  })
  void requestFailureUsesSafeGenericMessage(int status, String expected) {
    var response =
        handler.requestError(new ResponseStatusException(HttpStatus.valueOf(status), "secret"));
    assertEquals(status, response.getStatusCode().value());
    assertEquals(expected, response.getBody().message());
    verifyNoInteractions(events);
  }

  /** 未処理障害は一回だけ記録し、内部本文を利用者へ公開しない。 */
  @Test
  void unexpectedFailureIsLoggedOnceAndHidden() {
    var error = new IllegalStateException("secret");
    var response = handler.unexpected(error);
    assertEquals(500, response.getStatusCode().value());
    assertEquals("INTERNAL_ERROR", response.getBody().code());
    assertFalse(response.getBody().toString().contains("secret"));
    verify(events).failure(error);
    verifyNoMoreInteractions(events);
  }

  /** 共通入力分類を全値確認し、業務固有の項目定義を必要としない。 */
  @ParameterizedTest
  @CsvSource({"TOO_LONG,入力値が長すぎます。", "INVALID_CHARACTERS,使用できない文字が含まれています。"})
  void genericInputCategoriesHaveSafeMessages(InputValidationException.Code code, String message) {
    var error = new InputValidationException(code, "example");
    assertEquals(code, error.code());
    assertEquals("example", error.field());
    assertEquals(message, handler.input(error).getBody().message());
  }

  /** 要求の検証違反とサーバー側HTTP例外を分類する。 */
  @Test
  void validationAndServerErrorsUseSharedHandling() {
    assertEquals("VALIDATION_ERROR", handler.validation().getBody().code());
    var error = new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "secret");
    assertEquals(500, handler.requestError(error).getStatusCode().value());
    verify(events).failure(error);
    verifyNoMoreInteractions(events);
  }

  /** 概要: 日報参照の拒否文言を確認する。What: 不在と権限不足を別コード・別文言で区別する。 */
  @Test
  void reportRejectionDistinguishesMissingFromForbidden() {
    var missing = ApiError.reportRejection(true);
    assertEquals("NOT_FOUND", missing.code());
    assertEquals("対象の日報が見つかりません。", missing.message());
    assertNull(missing.field());
    var forbidden = ApiError.reportRejection(false);
    assertEquals("FORBIDDEN", forbidden.code());
    assertEquals("この操作を行う権限がありません。", forbidden.message());
    assertNull(forbidden.field());
  }

  /** 概要: 日報保存の固定拒否文言を確認する。What: 許可コードは固有文言、重複だけ項目名を添え、未知値は既定文言にする。 */
  @ParameterizedTest
  @CsvSource({
    "REPORT_WRITE_FORBIDDEN,この日報を登録・編集する権限がありません。,",
    "REPORT_WRITE_NOT_FOUND,対象の日報が見つかりません。,",
    "REPORT_NOT_EDITABLE,この状態の日報は編集できません。,",
    "REPORT_DATE_DUPLICATE,同じ日付の日報が既に登録されています。,reportDate"
  })
  void reportWriteUsesOnlyFixedMessages(String code, String message, String field) {
    var error = ApiError.reportWrite(code);
    assertEquals(code, error.code());
    assertEquals(message, error.message());
    assertEquals(field, error.field());
    assertTrue(error.details().isEmpty());
  }

  /** 概要: 未知の保存拒否コードを確認する。What: 固定候補外の値は文言・項目へ流さない。 */
  @Test
  void unknownReportWriteCodeFallsBackToTheDefaultMessage() {
    var error = ApiError.reportWrite("secret SQL");
    assertEquals("secret SQL", error.code());
    assertEquals("リクエストを処理できません。", error.message());
    assertNull(error.field());
  }

  /** 概要: 要求形式エラーの対応表を確認する。What: 全分岐を安全な文言へ割り当てる。 */
  @Test
  void requestErrorMapsEveryBranchToSafeMessages() {
    assertEquals(ApiError.of("VALIDATION_ERROR"), ApiError.requestError(400));
    assertEquals("REQUEST_ERROR", ApiError.requestError(401).code());
    assertEquals("認証が必要です。", ApiError.requestError(401).message());
    assertEquals(ApiError.of("FORBIDDEN").message(), ApiError.requestError(403).message());
    assertEquals("対象が見つかりません。", ApiError.requestError(404).message());
    assertEquals("対象の状態が変更されています。画面を再読み込みしてください。", ApiError.requestError(409).message());
    assertEquals("リクエストを処理できません。", ApiError.requestError(418).message());
  }

  /** 概要: JSONエラーのHTTP種別を保証する。 */
  @Test
  void writesJsonContentTypeAndStatus() throws Exception {
    var response = new org.springframework.mock.web.MockHttpServletResponse();
    ApiError.write(
        response, new tools.jackson.databind.ObjectMapper(), 401, ApiError.of("UNAUTHENTICATED"));
    assertEquals("application/json;charset=UTF-8", response.getContentType());
    assertEquals(401, response.getStatus());
    assertTrue(response.getContentAsString().contains("UNAUTHENTICATED"));
  }
}
