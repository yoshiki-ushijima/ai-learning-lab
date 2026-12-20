package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "holiday_types")
/** 休日種別の永続化データを表します。 */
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
  /** 休日種別を取得します。 */
  public String getHolidayType() { return holidayType; }
  /** 休日種別を設定します。 */
  public void setHolidayType(String holidayType) { this.holidayType = holidayType; }
  /** 休日種別名を取得します。 */
  public String getHolidayTypeName() { return holidayTypeName; }
  /** 休日種別名を設定します。 */
  public void setHolidayTypeName(String holidayTypeName) { this.holidayTypeName = holidayTypeName; }
  /** isRequiresWorkTime処理を実行します。 */
  public boolean isRequiresWorkTime() { return requiresWorkTime; }
  /** 勤務時間必須可否を設定します。 */
  public void setRequiresWorkTime(boolean requiresWorkTime) { this.requiresWorkTime = requiresWorkTime; }
  /** isAllowsWorkItems処理を実行します。 */
  public boolean isAllowsWorkItems() { return allowsWorkItems; }
  /** 作業項目の登録可否を設定します。 */
  public void setAllowsWorkItems(boolean allowsWorkItems) { this.allowsWorkItems = allowsWorkItems; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  /** isEnabled処理を実行します。 */
  public boolean isEnabled() { return enabled; }
  /** 有効状態を設定します。 */
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
