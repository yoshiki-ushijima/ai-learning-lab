package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "work_time_types")
/** 勤務時間種別の永続化データを表します。 */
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
  /** 勤務時間種別IDを取得します。 */
  public String getWorkTimeTypeId() { return workTimeTypeId; }
  /** 勤務時間種別IDを設定します。 */
  public void setWorkTimeTypeId(String workTimeTypeId) { this.workTimeTypeId = workTimeTypeId; }
  /** 勤務時間種別名を取得します。 */
  public String getWorkTimeTypeName() { return workTimeTypeName; }
  /** 勤務時間種別名を設定します。 */
  public void setWorkTimeTypeName(String workTimeTypeName) { this.workTimeTypeName = workTimeTypeName; }
  /** 通常勤務開始分を取得します。 */
  public Integer getRegularStartMinutes() { return regularStartMinutes; }
  /** 通常勤務開始分を設定します。 */
  public void setRegularStartMinutes(Integer regularStartMinutes) { this.regularStartMinutes = regularStartMinutes; }
  /** 通常勤務終了分を取得します。 */
  public Integer getRegularEndMinutes() { return regularEndMinutes; }
  /** 通常勤務終了分を設定します。 */
  public void setRegularEndMinutes(Integer regularEndMinutes) { this.regularEndMinutes = regularEndMinutes; }
  /** 深夜開始分を取得します。 */
  public Integer getNightStartMinutes() { return nightStartMinutes; }
  /** 深夜開始分を設定します。 */
  public void setNightStartMinutes(Integer nightStartMinutes) { this.nightStartMinutes = nightStartMinutes; }
  /** 深夜終了分を取得します。 */
  public Integer getNightEndMinutes() { return nightEndMinutes; }
  /** 深夜終了分を設定します。 */
  public void setNightEndMinutes(Integer nightEndMinutes) { this.nightEndMinutes = nightEndMinutes; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  /** isEnabled処理を実行します。 */
  public boolean isEnabled() { return enabled; }
  /** 有効状態を設定します。 */
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
