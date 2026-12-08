/**
 * 概要: APIが返す共通エラーのコード・文言・詳細を定義する。
 * How: 固定の安全な文言を選び、不変の詳細情報とJSON応答を作成する。
 */
package com.example.ailearninglab.shared.presentation;

import com.example.ailearninglab.shared.application.exception.InputValidationException;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import tools.jackson.databind.ObjectMapper;

/** 利用者向けエラー文言と応答をここで定義する。例外本文・入力値は受け取らない。 */
public record ApiError(
    String code,
    String message,
    List<Object> details,
    @JsonInclude(JsonInclude.Include.NON_NULL) String field) {

  /**
   * 概要: 保持するリストの外部変更を防ぐ。
   * How: 入力リストを防御コピーし、DTOの保持状態を保護する。
   */
  public ApiError {
    details = List.copyOf(details);
  }

  /**
   * 概要: 入力違反の共通APIエラーを作成する。
   * How: 固定コードから文言・項目を選び、詳細情報を応答形式へまとめる。
   */
  private static final java.util.Map<InputValidationException.Code, String> REPORT_INPUT_MESSAGES =
      java.util.Map.ofEntries(
          java.util.Map.entry(InputValidationException.Code.REPORT_BODY_INVALID, "入力内容の形式が不正です。"),
          java.util.Map.entry(InputValidationException.Code.REPORT_DATE_REQUIRED, "日付を入力してください。"),
          java.util.Map.entry(InputValidationException.Code.REPORT_DATE_INVALID, "日付が不正です。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_HOLIDAY_INVALID, "有効な休日区分を選択してください。"),
          java.util.Map.entry(InputValidationException.Code.REPORT_TIME_INVALID, "勤務時刻が不正です。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_TIME_ORDER, "勤務終了時刻は勤務開始時刻より後にしてください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_TIME_FORBIDDEN, "この休日区分では勤務時刻を登録できません。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_REMARKS_TOO_LONG, "備考は1000文字以内で入力してください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_ITEMS_REQUIRED, "作業明細を1件以上入力してください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_ITEMS_FORBIDDEN, "この休日区分では作業明細を登録できません。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_PROJECT_INVALID, "有効な案件を選択してください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_CATEGORY_INVALID, "有効な作業分類を選択してください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_MINUTES_INVALID, "作業時間は1分以上の整数で入力してください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_TOTAL_MISMATCH, "作業時間合計が実勤務時間と一致していません。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_RULE_UNAVAILABLE, "勤務設定を確認してください。"),
          java.util.Map.entry(
              InputValidationException.Code.REPORT_TIME_REQUIRED, "勤務時刻を入力してください。"));

  /** 概要: 共通と日報の入力文言を選ぶ。How: 固定辞書で分類し画面側の文言変換を不要にする。 */
  public static ApiError input(InputValidationException.Code code, String field) {
    if (isLoginCode(code)) return loginInput(code, field);
    String message = REPORT_INPUT_MESSAGES.get(code);
    return message == null ? commonInput(code, field) : reportInput(code, field, message);
  }

  /** 概要: ログイン入力の固定文言を返す。How: コードごとの確定文言だけを選び、入力値を含めない。 */
  public static ApiError loginInput(InputValidationException.Code code, String field) {
    String message =
        switch (code) {
          case LOGIN_ID_REQUIRED -> "ログインIDを入力してください。";
          case LOGIN_ID_TOO_LONG -> "ログインIDは80文字以内で入力してください。";
          case LOGIN_ID_INVALID_CHARACTERS -> "ログインIDが不正です";
          case PASSWORD_REQUIRED -> "パスワードを入力してください。";
          case PASSWORD_TOO_LONG -> "パスワードは72文字以内で入力してください。";
          case PASSWORD_INVALID_CHARACTERS -> "パスワードに改行、タブなどの制御文字は使用できません。";
          default -> throw new IllegalArgumentException("UNKNOWN_LOGIN_CODE");
        };
    return new ApiError(code.name(), message, List.of(), field);
  }

  private static boolean isLoginCode(InputValidationException.Code code) {
    return code.name().startsWith("LOGIN_ID_") || code.name().startsWith("PASSWORD_");
  }

  /** 概要: 日報入力の文言を選ぶ。How: 時刻必須だけ開始/終了の項目名を反映する。 */
  private static ApiError reportInput(
      InputValidationException.Code code, String field, String message) {
    String selected =
        code == InputValidationException.Code.REPORT_TIME_REQUIRED
            ? ("startTime".equals(field) ? "勤務開始時刻を入力してください。" : "勤務終了時刻を入力してください。")
            : message;
    return new ApiError(code.name(), selected, List.of(), field);
  }

  /** 概要: 既存の共通入力文言を維持する。How: 日報追加の文言と既存コードの契約を分ける。 */
  private static final java.util.Map<InputValidationException.Code, String> COMMON_INPUT_MESSAGES =
      java.util.Map.ofEntries(
          java.util.Map.entry(InputValidationException.Code.REQUIRED, "必須項目を入力してください。"),
          java.util.Map.entry(InputValidationException.Code.TOO_LONG, "入力値が長すぎます。"),
          java.util.Map.entry(
              InputValidationException.Code.INVALID_CHARACTERS, "使用できない文字が含まれています。"),
          java.util.Map.entry(InputValidationException.Code.SEARCH_QUERY_INVALID, "検索条件を確認してください。"),
          java.util.Map.entry(
              InputValidationException.Code.SEARCH_DATE_PAIR, "開始日と終了日は両方指定してください。"),
          java.util.Map.entry(
              InputValidationException.Code.SEARCH_DATE_FORMAT, "日付はyyyy-MM-dd形式の正しい日付を指定してください。"),
          java.util.Map.entry(
              InputValidationException.Code.SEARCH_DATE_ORDER, "終了日は開始日以降を指定してください。"),
          java.util.Map.entry(
              InputValidationException.Code.SEARCH_DATE_RANGE, "検索期間は開始日と終了日を含めて366日以内にしてください。"));

  /** 概要: 共通の入力違反を応答へ変換する。How: 既存の固定文言とfieldを維持する。 */
  private static ApiError commonInput(InputValidationException.Code code, String field) {
    String message = COMMON_INPUT_MESSAGES.get(code);
    if (message == null) throw new IllegalArgumentException("UNKNOWN_INPUT_CODE");
    return new ApiError(code.name(), message, List.of(), field);
  }

  /**
   * 概要: 固定コードのAPIエラーを作成する。
   * How: 定義済みコードに対応する安全な文言を選ぶ。
   */
  public static ApiError of(String code) {
    String message =
        switch (code) {
          case "INVALID_CREDENTIALS" -> "ログインIDまたはパスワードが正しくありません。";
          case "UNAUTHENTICATED" -> "ログインしてください。";
          case "SESSION_EXPIRED" -> "セッションの有効期限が切れました。再度ログインしてください。";
          case "FORBIDDEN" -> "操作を許可できません。画面を再読み込みして再度お試しください。";
          case "VALIDATION_ERROR" -> "入力値または検索条件を確認してください。";
          case "INTERNAL_ERROR" -> "処理に失敗しました。時間をおいて再度お試しください。";
          default -> "リクエストを処理できません。";
        };
    return new ApiError(code, message, List.of(), null);
  }

  /** 概要: 日報参照の拒否を応答にする。How: 認証側の既存FORBIDDEN文言を変更しない。 */
  public static ApiError reportRejection(boolean missing) {
    return new ApiError(
        missing ? "NOT_FOUND" : "FORBIDDEN",
        missing ? "対象の日報が見つかりません。" : "この操作を行う権限がありません。",
        List.of(),
        null);
  }

  /**
   * 概要: 内部障害のAPIエラーを作成する。
   * How: 内部例外の本文を公開せず固定の案内を返す。
   */

  /** 概要: 日報保存の固定拒否文言を返す。How: HTTP側でコードを選び文言をこの共通定義へ集約する。 */
  public static ApiError reportWrite(String code) {
    String message =
        switch (code) {
          case "REPORT_WRITE_FORBIDDEN" -> "この日報を登録・編集する権限がありません。";
          case "REPORT_WRITE_NOT_FOUND" -> "対象の日報が見つかりません。";
          case "REPORT_NOT_EDITABLE" -> "この状態の日報は編集できません。";
          case "REPORT_DATE_DUPLICATE" -> "同じ日付の日報が既に登録されています。";
          default -> "リクエストを処理できません。";
        };
    return new ApiError(
        code, message, List.of(), "REPORT_DATE_DUPLICATE".equals(code) ? "reportDate" : null);
  }

  /** 概要: 共通内部障害を返す。How: 安全な固定定義を再利用する。 */
  public static ApiError internalError() {
    return of("INTERNAL_ERROR");
  }

  /**
   * 概要: 要求形式のAPIエラーを作成する。
   * How: 要求形式の違反を固定の案内へ変換する。
   */
  public static ApiError requestError(int status) {
    return switch (status) {
      case 400 -> of("VALIDATION_ERROR");
      case 401 -> new ApiError("REQUEST_ERROR", "認証が必要です。", List.of(), null);
      case 403 -> new ApiError("REQUEST_ERROR", of("FORBIDDEN").message(), List.of(), null);
      case 404 -> new ApiError("REQUEST_ERROR", "対象が見つかりません。", List.of(), null);
      case 409 -> new ApiError("REQUEST_ERROR", "対象の状態が変更されています。画面を再読み込みしてください。", List.of(), null);
      default -> of("REQUEST_ERROR");
    };
  }

  /**
   * 概要: 共通エラーをHTTP応答へ書き込む。
   * How: HTTPステータスとJSONのContent-Typeを設定してObjectMapperで出力する。
   */
  public static void write(
      HttpServletResponse response, ObjectMapper mapper, int status, ApiError error)
      throws IOException {
    response.setStatus(status);
    response.setContentType("application/json;charset=UTF-8");
    mapper.writeValue(response.getOutputStream(), error);
  }
}
