package jp.co.ai.learning.lab.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jp.co.ai.learning.lab.backend.error.ApiFieldError;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import org.junit.jupiter.api.Test;

/** 時刻形式の変換と入力検証を検証します。 */
class TimeFormatTest {

  /** 有効なHH:mmを分数へ変換できることを検証します。 */
  @Test
  void parseToMinutes_parsesValidValue() {
    assertEquals(545, TimeFormat.parseToMinutes("09:05", "startTime"));
  }

  /** 不正な時刻形式を拒否することを検証します。 */
  @Test
  void parseToMinutes_rejectsInvalidFormat() {
    ApiValidationException ex = assertThrows(
        ApiValidationException.class, () -> TimeFormat.parseToMinutes("9:05", "startTime"));
    assertEquals(new ApiFieldError("startTime", "HH:mm形式で指定してください"), ex.errors().getFirst());
    assertThrows(ApiValidationException.class, () -> TimeFormat.parseToMinutes("24:00", "startTime"));
  }

  /** nullの時刻は未入力として扱うことを検証します。 */
  @Test
  void parseToMinutes_returnsNullForNullValue() {
    assertNull(TimeFormat.parseToMinutes(null, "startTime"));
  }

  /** 分数をHH:mmへ整形できることを検証します。 */
  @Test
  void format_formatsMinutes() {
    assertEquals("00:00", TimeFormat.format(0));
    assertEquals("23:59", TimeFormat.format(1439));
  }

  /** null分数は未入力として扱うことを検証します。 */
  @Test
  void format_returnsNullForNullMinutes() {
    assertNull(TimeFormat.format(null));
  }
}
