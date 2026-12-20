package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "break_types")
/** 休憩種別の永続化データを表します。 */
public class BreakTypeEntity {
  @Id
  @Column(name = "break_type_id", nullable = false, length = 20)
  private String breakTypeId;
  @Column(name = "break_type_name", nullable = false, length = 120)
  private String breakTypeName;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  @Column(name = "enabled", nullable = false)
  private boolean enabled;
  /** 休憩種別IDを取得します。 */
  public String getBreakTypeId() { return breakTypeId; }
  /** 休憩種別IDを設定します。 */
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  /** 休憩種別名を取得します。 */
  public String getBreakTypeName() { return breakTypeName; }
  /** 休憩種別名を設定します。 */
  public void setBreakTypeName(String breakTypeName) { this.breakTypeName = breakTypeName; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  /** isEnabled処理を実行します。 */
  public boolean isEnabled() { return enabled; }
  /** 有効状態を設定します。 */
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
