package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class BreakTypePeriodId implements Serializable {
  @Column(name = "break_type_id", nullable = false, length = 20)
  private String breakTypeId;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  public String getBreakTypeId() { return breakTypeId; }
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  public Integer getDisplayOrder() { return displayOrder; }
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }

  @Override
  public boolean equals(Object o) {
    if (this == o) { return true; }
    if (!(o instanceof BreakTypePeriodId that)) { return false; }
    return Objects.equals(breakTypeId, that.breakTypeId) && Objects.equals(displayOrder, that.displayOrder);
  }

  @Override
  public int hashCode() {
    return Objects.hash(breakTypeId, displayOrder);
  }
}
