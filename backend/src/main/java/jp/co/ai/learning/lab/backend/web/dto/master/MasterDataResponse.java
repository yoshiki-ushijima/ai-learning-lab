package jp.co.ai.learning.lab.backend.web.dto.master;

import java.util.List;

/** 画面で利用するマスターデータを表します。 */
public record MasterDataResponse(
    List<MasterDataOption> projects,
    List<MasterDataOption> workCategories,
    List<HolidayTypeOption> holidayTypes
) {
}
