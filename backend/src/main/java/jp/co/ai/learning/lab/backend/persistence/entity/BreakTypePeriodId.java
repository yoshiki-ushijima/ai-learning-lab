package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
/** 休憩時間帯を一意に識別する複合IDです。 */
public class BreakTypePeriodId implements Serializable {
  @Column(name = "break_type_id", nullable = false, length = 20)
  private String breakTypeId;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  /** 休憩種別IDを取得します。 */
  public String getBreakTypeId() { return breakTypeId; }
  /** 休憩種別IDを設定します。 */
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }

  @Override
  /** 複合IDの同値性を判定します。 */
  public boolean equals(Object o) {
    if (this == o) { return true; }
    if (!(o instanceof BreakTypePeriodId that)) { return false; }
    return Objects.equals(breakTypeId, that.breakTypeId) && Objects.equals(displayOrder, that.displayOrder);
  }

  @Override
  /** 複合IDのハッシュ値を返します。 */
  public int hashCode() {
    return Objects.hash(breakTypeId, displayOrder);
  }
}
