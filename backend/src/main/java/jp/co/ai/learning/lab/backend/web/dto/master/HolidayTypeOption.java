package jp.co.ai.learning.lab.backend.web.dto.master;

/** 休日種別の選択肢を表します。 */
public record HolidayTypeOption(
    String id,
    String name,
    Integer displayOrder,
    boolean requiresWorkTime,
    boolean allowsWorkItems,
    boolean enabled
) {
}
