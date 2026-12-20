package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "work_categories")
/** 作業分類の永続化データを表します。 */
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
  /** 作業分類IDを取得します。 */
  public String getWorkCategoryId() { return workCategoryId; }
  /** 作業分類IDを設定します。 */
  public void setWorkCategoryId(String workCategoryId) { this.workCategoryId = workCategoryId; }
  /** 作業分類名を取得します。 */
  public String getWorkCategoryName() { return workCategoryName; }
  /** 作業分類名を設定します。 */
  public void setWorkCategoryName(String workCategoryName) { this.workCategoryName = workCategoryName; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  /** isEnabled処理を実行します。 */
  public boolean isEnabled() { return enabled; }
  /** 有効状態を設定します。 */
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
