package jp.co.ai.learning.lab.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import org.junit.jupiter.api.Test;

class TimeFormatTest {

  @Test
  void parseToMinutes_parsesValidValue() {
    assertEquals(545, TimeFormat.parseToMinutes("09:05", "startTime"));
  }

  @Test
  void parseToMinutes_rejectsInvalidFormat() {
    assertThrows(ApiValidationException.class, () -> TimeFormat.parseToMinutes("9:05", "startTime"));
    assertThrows(ApiValidationException.class, () -> TimeFormat.parseToMinutes("24:00", "startTime"));
  }

  @Test
  void format_formatsMinutes() {
    assertEquals("00:00", TimeFormat.format(0));
    assertEquals("23:59", TimeFormat.format(1439));
  }
}
