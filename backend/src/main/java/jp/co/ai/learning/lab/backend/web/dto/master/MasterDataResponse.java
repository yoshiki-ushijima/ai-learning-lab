package jp.co.ai.learning.lab.backend.web.dto.master;

import java.util.List;

public record MasterDataResponse(
    List<MasterDataOption> projects,
    List<MasterDataOption> workCategories,
    List<HolidayTypeOption> holidayTypes
) {
}
