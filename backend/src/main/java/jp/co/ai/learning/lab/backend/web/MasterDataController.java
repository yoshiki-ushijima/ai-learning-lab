package jp.co.ai.learning.lab.backend.web;

import jp.co.ai.learning.lab.backend.service.MasterDataService;
import jp.co.ai.learning.lab.backend.web.dto.master.MasterDataResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/master-data")
/** マスターデータAPIを提供します。 */
public class MasterDataController {

  private final MasterDataService masterDataService;

  /** MasterDataControllerを初期化します。 */
  public MasterDataController(MasterDataService masterDataService) {
    this.masterDataService = masterDataService;
  }

  @GetMapping
  /** 画面用マスターデータを取得します。 */
  public MasterDataResponse getMasterData() {
    return masterDataService.getMasterData();
  }
}
