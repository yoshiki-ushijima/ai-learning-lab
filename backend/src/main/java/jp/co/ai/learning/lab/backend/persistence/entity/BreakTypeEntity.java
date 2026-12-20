package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "break_types")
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
  public String getBreakTypeId() { return breakTypeId; }
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  public String getBreakTypeName() { return breakTypeName; }
  public void setBreakTypeName(String breakTypeName) { this.breakTypeName = breakTypeName; }
  public Integer getDisplayOrder() { return displayOrder; }
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  public boolean isEnabled() { return enabled; }
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
