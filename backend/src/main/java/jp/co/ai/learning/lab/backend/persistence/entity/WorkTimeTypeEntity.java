package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "work_time_types")
public class WorkTimeTypeEntity {
  @Id
  @Column(name = "work_time_type_id", nullable = false, length = 20)
  private String workTimeTypeId;
  @Column(name = "work_time_type_name", nullable = false, length = 120)
  private String workTimeTypeName;
  @Column(name = "regular_start_minutes", nullable = false)
  private Integer regularStartMinutes;
  @Column(name = "regular_end_minutes", nullable = false)
  private Integer regularEndMinutes;
  @Column(name = "night_start_minutes", nullable = false)
  private Integer nightStartMinutes;
  @Column(name = "night_end_minutes", nullable = false)
  private Integer nightEndMinutes;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  @Column(name = "enabled", nullable = false)
  private boolean enabled;
  public String getWorkTimeTypeId() { return workTimeTypeId; }
  public void setWorkTimeTypeId(String workTimeTypeId) { this.workTimeTypeId = workTimeTypeId; }
  public String getWorkTimeTypeName() { return workTimeTypeName; }
  public void setWorkTimeTypeName(String workTimeTypeName) { this.workTimeTypeName = workTimeTypeName; }
  public Integer getRegularStartMinutes() { return regularStartMinutes; }
  public void setRegularStartMinutes(Integer regularStartMinutes) { this.regularStartMinutes = regularStartMinutes; }
  public Integer getRegularEndMinutes() { return regularEndMinutes; }
  public void setRegularEndMinutes(Integer regularEndMinutes) { this.regularEndMinutes = regularEndMinutes; }
  public Integer getNightStartMinutes() { return nightStartMinutes; }
  public void setNightStartMinutes(Integer nightStartMinutes) { this.nightStartMinutes = nightStartMinutes; }
  public Integer getNightEndMinutes() { return nightEndMinutes; }
  public void setNightEndMinutes(Integer nightEndMinutes) { this.nightEndMinutes = nightEndMinutes; }
  public Integer getDisplayOrder() { return displayOrder; }
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  public boolean isEnabled() { return enabled; }
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
