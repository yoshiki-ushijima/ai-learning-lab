package jp.co.ai.learning.lab.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.entity.HolidayTypeEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.ProjectEntity;
import jp.co.ai.learning.lab.backend.persistence.entity.WorkCategoryEntity;
import jp.co.ai.learning.lab.backend.persistence.repository.HolidayTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.ProjectRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.WorkCategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** マスターデータ構築処理を検証します。 */
@ExtendWith(MockitoExtension.class)
class MasterDataServiceTest {

  @Mock private ProjectRepository projectRepository;
  @Mock private WorkCategoryRepository workCategoryRepository;
  @Mock private HolidayTypeRepository holidayTypeRepository;

  private MasterDataService service;

  /** テスト対象を初期化します。 */
  @BeforeEach
  void setUp() {
    service = new MasterDataService(projectRepository, workCategoryRepository, holidayTypeRepository);
  }

  /** マスターデータが画面DTOへ変換されることを検証します。 */
  @Test
  void getMasterData_mapsAllRepositories() {
    when(projectRepository.findByEnabledTrueOrderByDisplayOrderAscProjectIdAsc()).thenReturn(List.of(project()));
    when(workCategoryRepository.findByEnabledTrueOrderByDisplayOrderAscWorkCategoryIdAsc()).thenReturn(List.of(category()));
    when(holidayTypeRepository.findByEnabledTrueOrderByDisplayOrderAscHolidayTypeAsc()).thenReturn(List.of(holiday()));

    var response = service.getMasterData();

    assertEquals("P1", response.projects().getFirst().id());
    assertEquals("C1", response.workCategories().getFirst().id());
    assertEquals("WORK", response.holidayTypes().getFirst().id());
    assertEquals(true, response.holidayTypes().getFirst().requiresWorkTime());
  }

  /** 案件エンティティを生成します。 */
  private ProjectEntity project() {
    ProjectEntity row = new ProjectEntity();
    row.setProjectId("P1");
    row.setProjectName("案件1");
    row.setDisplayOrder(1);
    row.setEnabled(true);
    return row;
  }

  /** 作業分類エンティティを生成します。 */
  private WorkCategoryEntity category() {
    WorkCategoryEntity row = new WorkCategoryEntity();
    row.setWorkCategoryId("C1");
    row.setWorkCategoryName("分類1");
    row.setDisplayOrder(1);
    row.setEnabled(true);
    return row;
  }

  /** 休日種別エンティティを生成します。 */
  private HolidayTypeEntity holiday() {
    HolidayTypeEntity row = new HolidayTypeEntity();
    row.setHolidayType("WORK");
    row.setHolidayTypeName("出勤");
    row.setDisplayOrder(1);
    row.setRequiresWorkTime(true);
    row.setAllowsWorkItems(true);
    row.setEnabled(true);
    return row;
  }
}
