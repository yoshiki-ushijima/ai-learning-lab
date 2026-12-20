package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "work_categories")
public class WorkCategoryEntity {
  @Id
  @Column(name = "work_category_id", nullable = false, length = 20)
  private String workCategoryId;
  @Column(name = "work_category_name", nullable = false, length = 120)
  private String workCategoryName;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  @Column(name = "enabled", nullable = false)
  private boolean enabled;
  public String getWorkCategoryId() { return workCategoryId; }
  public void setWorkCategoryId(String workCategoryId) { this.workCategoryId = workCategoryId; }
  public String getWorkCategoryName() { return workCategoryName; }
  public void setWorkCategoryName(String workCategoryName) { this.workCategoryName = workCategoryName; }
  public Integer getDisplayOrder() { return displayOrder; }
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  public boolean isEnabled() { return enabled; }
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
