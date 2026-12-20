package jp.co.ai.learning.lab.backend.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;
import jp.co.ai.learning.lab.backend.error.ApiFieldError;
import jp.co.ai.learning.lab.backend.error.ApiValidationException;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import jp.co.ai.learning.lab.backend.service.DailyReportService;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportResponse;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSearchRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSummaryResponse;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportUpsertRequest;
import jp.co.ai.learning.lab.backend.web.dto.report.SearchOptionsResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/daily-reports")
/** 日報関連のAPIを提供します。 */
public class DailyReportController {

  private final DailyReportService dailyReportService;

  /** DailyReportControllerを初期化します。 */
  public DailyReportController(DailyReportService dailyReportService) {
    this.dailyReportService = dailyReportService;
  }

  @GetMapping
  /** 条件と権限に基づいて日報を検索します。 */
  public List<DailyReportSummaryResponse> search(
      @RequestParam(required = false) String month,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) String employeeId,
      @RequestParam(required = false) String groupId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String holidayType,
      @AuthenticationPrincipal AppPrincipal principal,
      HttpServletRequest httpRequest) {
    validateSearchParameters(httpRequest);
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        parseYearMonth(month, "month"),
        parseDate(from, "from"),
        parseDate(to, "to"),
        employeeId,
        groupId,
        parseStatus(status),
        holidayType);
    return dailyReportService.search(request, principal);
  }

  @GetMapping("/options")
  /** 日報検索の選択肢を返します。 */
  public SearchOptionsResponse options(@AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.getSearchOptions(principal);
  }

  @GetMapping("/{id}")
  /** 指定IDの日報を返します。 */
  public DailyReportResponse get(@PathVariable String id, @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.getById(id, principal);
  }

  @PutMapping("/{id}")
  /** 入力内容を検証して日報を更新します。 */
  public DailyReportResponse update(
      @PathVariable String id,
      @Valid @RequestBody DailyReportUpsertRequest request,
      @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.update(id, request, principal);
  }

  @GetMapping("/date/{date}")
  /** 指定日付の利用者日報を取得します。 */
  public DailyReportResponse getByDate(
      @PathVariable String date,
      @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.getByDate(parseDate(date, "date"), principal);
  }

  @PostMapping
  /** 入力内容を検証して日報を登録します。 */
  public DailyReportResponse create(
      @Valid @RequestBody DailyReportUpsertRequest request,
      @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.create(request, principal);
  }

  /** 検索パラメーターの指定を検証します。 */
  private void validateSearchParameters(HttpServletRequest request) {
    Set<String> allowed = Set.of("month", "from", "to", "employeeId", "groupId", "status", "holidayType");
    List<ApiFieldError> errors = new java.util.ArrayList<>();
    request.getParameterMap().forEach((name, values) -> {
      if (!allowed.contains(name)) {
        errors.add(new ApiFieldError(name, "不明な検索条件です"));
      }
      if (values.length != 1) {
        errors.add(new ApiFieldError(name, "検索条件は重複して指定できません"));
      }
      if (values.length == 1 && values[0].isBlank()) {
        errors.add(new ApiFieldError(name, "検索条件を空で指定できません"));
      }
    });
    if (!errors.isEmpty()) {
      throw new ApiValidationException("入力内容に誤りがあります", errors);
    }
  }

  /** 年月文字列を解析します。 */
  private YearMonth parseYearMonth(String value, String fieldName) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return YearMonth.parse(value);
    } catch (DateTimeParseException ex) {
      throw new ApiValidationException(
          "入力内容に誤りがあります", List.of(new ApiFieldError(fieldName, "yyyy-MM形式で指定してください")));
    }
  }

  /** 日付文字列を解析します。 */
  private LocalDate parseDate(String value, String fieldName) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException ex) {
      throw new ApiValidationException(
          "入力内容に誤りがあります", List.of(new ApiFieldError(fieldName, "yyyy-MM-dd形式で指定してください")));
    }
  }

  /** 承認状態文字列を解析します。 */
  private ApprovalStatus parseStatus(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return ApprovalStatus.valueOf(value);
    } catch (IllegalArgumentException ex) {
      throw new ApiValidationException(
          "入力内容に誤りがあります", List.of(new ApiFieldError("status", "DRAFT、PENDING、REJECTED、APPROVEDのいずれかを指定してください")));
    }
  }
}
