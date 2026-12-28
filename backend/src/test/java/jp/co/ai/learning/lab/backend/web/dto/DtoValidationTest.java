package jp.co.ai.learning.lab.backend.web.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.List;
import jp.co.ai.learning.lab.backend.web.dto.auth.LoginRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportUpsertRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportWorkItemRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** DTOのBean Validation制約を検証します。 */
class DtoValidationTest {

  private Validator validator;

  /** バリデーターを初期化します。 */
  @BeforeEach
  void setUp() {
    validator = Validation.buildDefaultValidatorFactory().getValidator();
  }

  /** ログインDTOの必須制約を検証します。 */
  @Test
  void loginRequest_requiresBothFields() {
    LoginRequest request = new LoginRequest("", "");

    var violations = validator.validate(request);

    assertEquals(2, violations.size());
  }

  /** ログインIDのフル桁±1境界をBean Validationで検証します。 */
  @Test
  void loginRequest_validatesLoginIdLengthBoundaries() {
    assertTrue(validator.validate(new LoginRequest("a".repeat(79), "password")).isEmpty());
    assertTrue(validator.validate(new LoginRequest("a".repeat(80), "password")).isEmpty());
    assertTrue(validator.validate(new LoginRequest("a".repeat(81), "password"))
        .stream().anyMatch(v -> v.getPropertyPath().toString().equals("loginId")));
  }

  /** パスワードのフル桁±1境界をBean Validationで検証します。 */
  @Test
  void loginRequest_validatesPasswordLengthBoundaries() {
    assertTrue(validator.validate(new LoginRequest("login1", "a".repeat(72))).isEmpty());
    assertTrue(validator.validate(new LoginRequest("login1", "a".repeat(73)))
        .stream().anyMatch(v -> v.getPropertyPath().toString().equals("password")));
  }

  /** 日報DTOのネスト制約が機能することを検証します。 */
  @Test
  void dailyReportUpsertRequest_validatesNestedWorkItems() {
    DailyReportUpsertRequest request = new DailyReportUpsertRequest(
        LocalDate.of(2026, 12, 1),
        "WORK",
        "09:00",
        "10:00",
        null,
        List.of(new DailyReportWorkItemRequest("", "", 0)));

    var violations = validator.validate(request);

    assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().contains("workItems")));
  }
}
