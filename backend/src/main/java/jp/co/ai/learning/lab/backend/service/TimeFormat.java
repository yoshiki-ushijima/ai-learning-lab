package jp.co.ai.learning.lab.backend.service;

import java.util.regex.Pattern;
import jp.co.ai.learning.lab.backend.error.ApiFieldError;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;

/** 時刻値と分単位値の変換を提供します。 */
public final class TimeFormat {
  private static final Pattern HHMM = Pattern.compile("^([01][0-9]|2[0-3]):([0-5][0-9])$");

  /** TimeFormatを初期化します。 */
  private TimeFormat() {
  }

  /** 時刻文字列を0時からの分数へ変換します。 */
  public static Integer parseToMinutes(String value, String fieldName) {
    if (value == null) {
      return null;
    }
    var matcher = HHMM.matcher(value);
    if (!matcher.matches()) {
      throw new ApiValidationException(
          "入力内容に誤りがあります", java.util.List.of(new ApiFieldError(fieldName, "HH:mm形式で指定してください")));
    }
    int hour = Integer.parseInt(matcher.group(1));
    int minute = Integer.parseInt(matcher.group(2));
    return hour * 60 + minute;
  }

  /** 分数を時刻文字列へ整形します。 */
  public static String format(Integer minutes) {
    if (minutes == null) {
      return null;
    }
    int h = minutes / 60;
    int m = minutes % 60;
    return "%02d:%02d".formatted(h, m);
  }
}
