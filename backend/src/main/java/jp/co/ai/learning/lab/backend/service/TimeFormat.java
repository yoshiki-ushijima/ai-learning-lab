package jp.co.ai.learning.lab.backend.service;

import java.util.regex.Pattern;
import jp.co.ai.learning.lab.backend.error.ApiFieldError;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;

public final class TimeFormat {
  private static final Pattern HHMM = Pattern.compile("^([01][0-9]|2[0-3]):([0-5][0-9])$");

  private TimeFormat() {
  }

  public static Integer parseToMinutes(String value, String fieldName) {
    if (value == null) {
      return null;
    }
    var matcher = HHMM.matcher(value);
    if (!matcher.matches()) {
      throw new ApiValidationException(
          "Request validation failed", java.util.List.of(new ApiFieldError(fieldName, "must be HH:mm format")));
    }
    int hour = Integer.parseInt(matcher.group(1));
    int minute = Integer.parseInt(matcher.group(2));
    return hour * 60 + minute;
  }

  public static String format(Integer minutes) {
    if (minutes == null) {
      return null;
    }
    int h = minutes / 60;
    int m = minutes % 60;
    return "%02d:%02d".formatted(h, m);
  }
}
