package jp.co.ai.learning.lab.backend.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import jp.co.ai.learning.lab.backend.service.DailyReportService;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

/** 日報コントローラーの入力検証を検証します。 */
@ExtendWith(MockitoExtension.class)
class DailyReportControllerTest {

  @Mock private DailyReportService dailyReportService;

  /** 正常検索でパラメーターが条件DTOへ変換されることを検証します。 */
  @Test
  void search_parsesRequestParameters() {
    DailyReportController controller = new DailyReportController(dailyReportService);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    request.setParameter("month", "2026-12");
    request.setParameter("status", "DRAFT");
    when(dailyReportService.search(any(DailyReportSearchRequest.class), any(AppPrincipal.class))).thenReturn(List.of());

    controller.search("2026-12", null, null, null, null, "DRAFT", null, principal(), request);
    ArgumentCaptor<DailyReportSearchRequest> captor = ArgumentCaptor.forClass(DailyReportSearchRequest.class);
    verify(dailyReportService).search(captor.capture(), any(AppPrincipal.class));

    assertEquals(YearMonth.of(2026, 12), captor.getValue().month());
    assertEquals(jp.co.ai.learning.lab.backend.domain.ApprovalStatus.DRAFT, captor.getValue().status());
  }

  /** 空文字の検索条件を拒否することを検証します。 */
  @Test
  void search_rejectsBlankParameter() {
    DailyReportController controller = new DailyReportController(dailyReportService);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    request.setParameter("month", "");

    assertThrows(ApiValidationException.class, () ->
        controller.search("", null, null, null, null, null, null, principal(), request));
  }

  /** 不正な年月形式を拒否することを検証します。 */
  @Test
  void search_rejectsInvalidMonth() {
    DailyReportController controller = new DailyReportController(dailyReportService);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    request.setParameter("month", "2026/12");

    assertThrows(ApiValidationException.class, () ->
        controller.search("2026/12", null, null, null, null, null, null, principal(), request));
  }

  /** 不正な日付形式を拒否することを検証します。 */
  @Test
  void getByDate_rejectsInvalidDate() {
    DailyReportController controller = new DailyReportController(dailyReportService);

    assertThrows(ApiValidationException.class, () -> controller.getByDate("2026/12/01", principal()));
  }

  /** 不明な承認状態を拒否することを検証します。 */
  @Test
  void search_rejectsInvalidStatus() {
    DailyReportController controller = new DailyReportController(dailyReportService);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/daily-reports");
    request.setParameter("status", "INVALID");

    assertThrows(ApiValidationException.class, () ->
        controller.search(null, null, null, null, null, "INVALID", null, principal(), request));
  }

  /** 認証主体を生成します。 */
  private AppPrincipal principal() {
    return new AppPrincipal("U1", "login1", "E1", "社員", "hash", UserRole.EMPLOYEE);
  }
}
