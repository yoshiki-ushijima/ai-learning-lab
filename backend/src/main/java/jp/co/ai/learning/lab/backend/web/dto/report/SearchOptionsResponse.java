package jp.co.ai.learning.lab.backend.web.dto.report;

import java.util.List;
import jp.co.ai.learning.lab.backend.web.dto.master.HolidayTypeOption;

/** 日報検索用の選択肢を表します。 */
public record SearchOptionsResponse(
    List<Option> statuses,
    List<HolidayTypeOption> holidayTypes,
    List<Option> groups,
    List<Option> employees
) {
  /** 識別子と名称の選択肢を表します。 */
  public record Option(String id, String name) {
  }
}
