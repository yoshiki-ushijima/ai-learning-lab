package jp.co.ai.learning.lab.backend.web.dto.master;

public record HolidayTypeOption(
    String id,
    String name,
    Integer displayOrder,
    boolean requiresWorkTime,
    boolean allowsWorkItems,
    boolean enabled
) {
}
