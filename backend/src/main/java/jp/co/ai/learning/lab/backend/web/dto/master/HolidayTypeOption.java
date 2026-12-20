package jp.co.ai.learning.lab.backend.web.dto.master;

public record HolidayTypeOption(
    String holidayType,
    String holidayTypeName,
    Integer displayOrder,
    boolean requiresWorkTime,
    boolean allowsWorkItems,
    boolean enabled
) {
}
