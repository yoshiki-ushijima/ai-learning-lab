package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "break_type_periods")
public class BreakTypePeriodEntity {
  @EmbeddedId
  private BreakTypePeriodId id;
  @Column(name = "start_minutes", nullable = false)
  private Integer startMinutes;
  @Column(name = "end_minutes", nullable = false)
  private Integer endMinutes;
  public BreakTypePeriodId getId() { return id; }
  public void setId(BreakTypePeriodId id) { this.id = id; }
  public Integer getStartMinutes() { return startMinutes; }
  public void setStartMinutes(Integer startMinutes) { this.startMinutes = startMinutes; }
  public Integer getEndMinutes() { return endMinutes; }
  public void setEndMinutes(Integer endMinutes) { this.endMinutes = endMinutes; }
}
