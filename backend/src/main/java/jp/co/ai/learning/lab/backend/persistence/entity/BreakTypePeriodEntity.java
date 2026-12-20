package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "break_type_periods")
/** 休憩種別ごとの休憩時間帯の永続化データを表します。 */
public class BreakTypePeriodEntity {
  @EmbeddedId
  private BreakTypePeriodId id;
  @Column(name = "start_minutes", nullable = false)
  private Integer startMinutes;
  @Column(name = "end_minutes", nullable = false)
  private Integer endMinutes;
  /** IDを取得します。 */
  public BreakTypePeriodId getId() { return id; }
  /** IDを設定します。 */
  public void setId(BreakTypePeriodId id) { this.id = id; }
  /** 開始分を取得します。 */
  public Integer getStartMinutes() { return startMinutes; }
  /** 開始分を設定します。 */
  public void setStartMinutes(Integer startMinutes) { this.startMinutes = startMinutes; }
  /** 終了分を取得します。 */
  public Integer getEndMinutes() { return endMinutes; }
  /** 終了分を設定します。 */
  public void setEndMinutes(Integer endMinutes) { this.endMinutes = endMinutes; }
}
