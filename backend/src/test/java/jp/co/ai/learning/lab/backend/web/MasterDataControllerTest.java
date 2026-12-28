package jp.co.ai.learning.lab.backend.web;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

import java.util.List;
import jp.co.ai.learning.lab.backend.service.MasterDataService;
import jp.co.ai.learning.lab.backend.web.dto.master.MasterDataResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** マスターデータコントローラーの委譲を検証します。 */
@ExtendWith(MockitoExtension.class)
class MasterDataControllerTest {

  @Mock private MasterDataService masterDataService;

  /** サービス結果をそのまま返すことを検証します。 */
  @Test
  void getMasterData_delegatesToService() {
    MasterDataController controller = new MasterDataController(masterDataService);
    MasterDataResponse expected = new MasterDataResponse(List.of(), List.of(), List.of());
    when(masterDataService.getMasterData()).thenReturn(expected);

    MasterDataResponse actual = controller.getMasterData();

    assertSame(expected, actual);
  }
}
