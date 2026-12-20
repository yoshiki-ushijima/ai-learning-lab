package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "holiday_types")
public class HolidayTypeEntity {
  @Id
  @Column(name = "holiday_type", nullable = false, length = 20)
  private String holidayType;
  @Column(name = "holiday_type_name", nullable = false, length = 120)
  private String holidayTypeName;
  @Column(name = "requires_work_time", nullable = false)
  private boolean requiresWorkTime;
  @Column(name = "allows_work_items", nullable = false)
  private boolean allowsWorkItems;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  @Column(name = "enabled", nullable = false)
  private boolean enabled;
  public String getHolidayType() { return holidayType; }
  public void setHolidayType(String holidayType) { this.holidayType = holidayType; }
  public String getHolidayTypeName() { return holidayTypeName; }
  public void setHolidayTypeName(String holidayTypeName) { this.holidayTypeName = holidayTypeName; }
  public boolean isRequiresWorkTime() { return requiresWorkTime; }
  public void setRequiresWorkTime(boolean requiresWorkTime) { this.requiresWorkTime = requiresWorkTime; }
  public boolean isAllowsWorkItems() { return allowsWorkItems; }
  public void setAllowsWorkItems(boolean allowsWorkItems) { this.allowsWorkItems = allowsWorkItems; }
  public Integer getDisplayOrder() { return displayOrder; }
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  public boolean isEnabled() { return enabled; }
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
