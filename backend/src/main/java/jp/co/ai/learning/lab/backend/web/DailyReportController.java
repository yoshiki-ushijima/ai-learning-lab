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
public class DailyReportController {

  private final DailyReportService dailyReportService;

  public DailyReportController(DailyReportService dailyReportService) {
    this.dailyReportService = dailyReportService;
  }

  @GetMapping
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
  public SearchOptionsResponse options(@AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.getSearchOptions(principal);
  }

  @GetMapping("/{id}")
  public DailyReportResponse get(@PathVariable String id, @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.getById(id, principal);
  }

  @PutMapping("/{id}")
  public DailyReportResponse update(
      @PathVariable String id,
      @Valid @RequestBody DailyReportUpsertRequest request,
      @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.update(id, request, principal);
  }

  @GetMapping("/date/{date}")
  public DailyReportResponse getByDate(
      @PathVariable String date,
      @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.getByDate(parseDate(date, "date"), principal);
  }

  @PostMapping
  public DailyReportResponse create(
      @Valid @RequestBody DailyReportUpsertRequest request,
      @AuthenticationPrincipal AppPrincipal principal) {
    return dailyReportService.create(request, principal);
  }

  private void validateSearchParameters(HttpServletRequest request) {
    Set<String> allowed = Set.of("month", "from", "to", "employeeId", "groupId", "status", "holidayType");
    List<ApiFieldError> errors = new java.util.ArrayList<>();
    request.getParameterMap().forEach((name, values) -> {
      if (!allowed.contains(name)) {
        errors.add(new ApiFieldError(name, "unknown search parameter"));
      }
      if (values.length != 1) {
        errors.add(new ApiFieldError(name, "search parameter must not be duplicated"));
      }
      if (values.length == 1 && values[0].isBlank()) {
        errors.add(new ApiFieldError(name, "search parameter must not be empty"));
      }
    });
    if (!errors.isEmpty()) {
      throw new ApiValidationException("Request validation failed", errors);
    }
  }

  private YearMonth parseYearMonth(String value, String fieldName) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return YearMonth.parse(value);
    } catch (DateTimeParseException ex) {
      throw new ApiValidationException(
          "Request validation failed", List.of(new ApiFieldError(fieldName, "must be yyyy-MM format")));
    }
  }

  private LocalDate parseDate(String value, String fieldName) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException ex) {
      throw new ApiValidationException(
          "Request validation failed", List.of(new ApiFieldError(fieldName, "must be yyyy-MM-dd format")));
    }
  }

  private ApprovalStatus parseStatus(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return ApprovalStatus.valueOf(value);
    } catch (IllegalArgumentException ex) {
      throw new ApiValidationException(
          "Request validation failed", List.of(new ApiFieldError("status", "must be one of DRAFT/PENDING/REJECTED/APPROVED")));
    }
  }
}
