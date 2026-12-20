package jp.co.ai.learning.lab.backend.service;

import java.util.List;
import jp.co.ai.learning.lab.backend.persistence.repository.HolidayTypeRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.ProjectRepository;
import jp.co.ai.learning.lab.backend.persistence.repository.WorkCategoryRepository;
import jp.co.ai.learning.lab.backend.web.dto.master.HolidayTypeOption;
import jp.co.ai.learning.lab.backend.web.dto.master.MasterDataOption;
import jp.co.ai.learning.lab.backend.web.dto.master.MasterDataResponse;
import org.springframework.stereotype.Service;

@Service
/** 画面用マスターデータを組み立てます。 */
public class MasterDataService {

  private final ProjectRepository projectRepository;
  private final WorkCategoryRepository workCategoryRepository;
  private final HolidayTypeRepository holidayTypeRepository;

  /** MasterDataServiceを初期化します。 */
  public MasterDataService(
      ProjectRepository projectRepository,
      WorkCategoryRepository workCategoryRepository,
      HolidayTypeRepository holidayTypeRepository) {
    this.projectRepository = projectRepository;
    this.workCategoryRepository = workCategoryRepository;
    this.holidayTypeRepository = holidayTypeRepository;
  }

  /** 画面用マスターデータを取得します。 */
  public MasterDataResponse getMasterData() {
    List<MasterDataOption> projects = projectRepository.findByEnabledTrueOrderByDisplayOrderAscProjectIdAsc().stream()
        .map(row -> new MasterDataOption(row.getProjectId(), row.getProjectName(), row.getDisplayOrder()))
        .toList();
    List<MasterDataOption> workCategories =
        workCategoryRepository.findByEnabledTrueOrderByDisplayOrderAscWorkCategoryIdAsc().stream()
            .map(row -> new MasterDataOption(row.getWorkCategoryId(), row.getWorkCategoryName(), row.getDisplayOrder()))
            .toList();
    List<HolidayTypeOption> holidayTypes = holidayTypeRepository.findByEnabledTrueOrderByDisplayOrderAscHolidayTypeAsc().stream()
        .map(row -> new HolidayTypeOption(
            row.getHolidayType(),
            row.getHolidayTypeName(),
            row.getDisplayOrder(),
            row.isRequiresWorkTime(),
            row.isAllowsWorkItems(),
            row.isEnabled()))
        .toList();
    return new MasterDataResponse(projects, workCategories, holidayTypes);
  }
}
