package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "daily_report_work_items")
/** 日報に紐づく作業項目の永続化データを表します。 */
public class DailyReportWorkItemEntity {
  @Id
  @Column(name = "work_item_id", nullable = false, length = 40)
  private String workItemId;
  @Column(name = "report_id", nullable = false, length = 40)
  private String reportId;
  @Column(name = "project_id", nullable = false, length = 20)
  private String projectId;
  @Column(name = "work_category_id", nullable = false, length = 20)
  private String workCategoryId;
  @Column(name = "work_minutes", nullable = false)
  private Integer workMinutes;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  /** 作業項目IDを取得します。 */
  public String getWorkItemId() { return workItemId; }
  /** 作業項目IDを設定します。 */
  public void setWorkItemId(String workItemId) { this.workItemId = workItemId; }
  /** 日報IDを取得します。 */
  public String getReportId() { return reportId; }
  /** 日報IDを設定します。 */
  public void setReportId(String reportId) { this.reportId = reportId; }
  /** プロジェクトIDを取得します。 */
  public String getProjectId() { return projectId; }
  /** プロジェクトIDを設定します。 */
  public void setProjectId(String projectId) { this.projectId = projectId; }
  /** 作業分類IDを取得します。 */
  public String getWorkCategoryId() { return workCategoryId; }
  /** 作業分類IDを設定します。 */
  public void setWorkCategoryId(String workCategoryId) { this.workCategoryId = workCategoryId; }
  /** 勤務時間（分）を取得します。 */
  public Integer getWorkMinutes() { return workMinutes; }
  /** 勤務時間（分）を設定します。 */
  public void setWorkMinutes(Integer workMinutes) { this.workMinutes = workMinutes; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
}
