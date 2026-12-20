package jp.co.ai.learning.lab.backend.web.dto.report;

import java.util.List;
import jp.co.ai.learning.lab.backend.web.dto.master.HolidayTypeOption;

public record SearchOptionsResponse(
    List<Option> statuses,
    List<HolidayTypeOption> holidayTypes,
    List<Option> groups,
    List<Option> employees
) {
  public record Option(String id, String name) {
  }
}
