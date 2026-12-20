package jp.co.ai.learning.lab.backend.web.dto.master;

/** マスターデータの選択肢を表します。 */
public record MasterDataOption(
    String id,
    String name,
    Integer displayOrder
) {
}
