package jp.co.ai.learning.lab.backend.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import jp.co.ai.learning.lab.backend.domain.UserRole;
import jp.co.ai.learning.lab.backend.persistence.repository.BreakTypePeriodRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.BreakTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.DailyReportRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.DailyReportWorkItemRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.HolidayTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.ProjectRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.WorkCategoryRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.WorkTimeTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.entity.DailyReportEntity;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import jp.co.ai.learning.lab.backend.web.dto.report.DailyReportSearchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

/** 日報検索サービスの検索条件処理を検証します。 */
@ExtendWith(MockitoExtension.class)
class DailyReportServiceTest {

  @Mock private DailyReportRepository dailyReportRepository;
  @Mock private DailyReportWorkItemRepository dailyReportWorkItemRepository;
  @Mock private UserRepository userRepository;
  @Mock private HolidayTypeRepository holidayTypeRepository;
  @Mock private BreakTypeRepository breakTypeRepository;
  @Mock private BreakTypePeriodRepository breakTypePeriodRepository;
  @Mock private WorkTimeTypeRepository workTimeTypeRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private WorkCategoryRepository workCategoryRepository;
  @Mock private AuthorizationService authorizationService;

  private DailyReportService service;

  /** テスト対象を初期化します。 */
  @BeforeEach
  void setUp() {
    service = new DailyReportService(
        dailyReportRepository,
        dailyReportWorkItemRepository,
        userRepository,
        holidayTypeRepository,
        breakTypeRepository,
        breakTypePeriodRepository,
        workTimeTypeRepository,
        projectRepository,
        workCategoryRepository,
        authorizationService);
  }

  /** 開始日のみを指定した検索で明細がなければ空の結果を返すことを検証します。 */
  @Test
  void searchWithOnlyFromReturnsEmptyResult() {
    when(dailyReportRepository.findAll(
        org.mockito.ArgumentMatchers.<Specification<DailyReportEntity>>any(),
        any(org.springframework.data.domain.Sort.class)))
        .thenReturn(java.util.List.of());
    DailyReportSearchRequest request = new DailyReportSearchRequest(
        YearMonth.of(2026, 12),
        LocalDate.of(2027, 1, 1),
        null,
        null,
        null,
        null,
        null);
    AppPrincipal admin = new AppPrincipal("ADMIN-001", "admin001", "ADM001", "管理者", "x", UserRole.ADMIN);

    assertTrue(service.search(request, admin).isEmpty());
  }
}
