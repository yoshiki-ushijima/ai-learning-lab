/**
 * 概要: 入力違反の固定コードと対象項目を伝える。
 * How: 例外には業務コードを保持し、HTTP応答の生成はpresentationへ委ねる。
 */
package com.example.ailearninglab.shared.application.exception;

/** 入力値を保持せず、入力違反の固定コードと項目だけを通知する。 */
public class InputValidationException extends RuntimeException {
  public enum Code {
    REPORT_BODY_INVALID,
    REPORT_DATE_REQUIRED,
    REPORT_DATE_INVALID,
    REPORT_HOLIDAY_INVALID,
    REPORT_TIME_REQUIRED,
    REPORT_TIME_INVALID,
    REPORT_TIME_ORDER,
    REPORT_TIME_FORBIDDEN,
    REPORT_REMARKS_TOO_LONG,
    REPORT_ITEMS_REQUIRED,
    REPORT_ITEMS_FORBIDDEN,
    REPORT_PROJECT_INVALID,
    REPORT_CATEGORY_INVALID,
    REPORT_MINUTES_INVALID,
    REPORT_TOTAL_MISMATCH,
    REPORT_RULE_UNAVAILABLE,
    REQUIRED,
    TOO_LONG,
    INVALID_CHARACTERS,
    SEARCH_QUERY_INVALID,
    SEARCH_DATE_PAIR,
    SEARCH_DATE_FORMAT,
    SEARCH_DATE_ORDER,
    SEARCH_DATE_RANGE,
    LOGIN_ID_REQUIRED,
    LOGIN_ID_TOO_LONG,
    LOGIN_ID_INVALID_CHARACTERS,
    PASSWORD_REQUIRED,
    PASSWORD_TOO_LONG,
    PASSWORD_INVALID_CHARACTERS
  }

  private final Code code;
  private final String field;

  /**
   * 概要: 固定コードの入力違反を作成する。
   * How: 入力値を保持せず、違反コードを例外の状態として保存する。
   */
  public InputValidationException(Code code, String field) {
    super(code.name());
    this.code = code;
    this.field = field;
  }

  /**
   * 概要: 入力エラーの固定コードを返す。
   * How: 例外が保持するコードを参照する。
   */
  public Code code() {
    return code;
  }

  /**
   * 概要: 入力エラーの対象項目名を返す。
   * How: 固定コードが保持する項目名を参照する。
   */
  public String field() {
    return field;
  }
}
