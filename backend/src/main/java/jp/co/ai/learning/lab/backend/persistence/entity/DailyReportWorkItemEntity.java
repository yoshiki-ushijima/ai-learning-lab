package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "daily_report_work_items")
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
  public String getWorkItemId() { return workItemId; }
  public void setWorkItemId(String workItemId) { this.workItemId = workItemId; }
  public String getReportId() { return reportId; }
  public void setReportId(String reportId) { this.reportId = reportId; }
  public String getProjectId() { return projectId; }
  public void setProjectId(String projectId) { this.projectId = projectId; }
  public String getWorkCategoryId() { return workCategoryId; }
  public void setWorkCategoryId(String workCategoryId) { this.workCategoryId = workCategoryId; }
  public Integer getWorkMinutes() { return workMinutes; }
  public void setWorkMinutes(Integer workMinutes) { this.workMinutes = workMinutes; }
  public Integer getDisplayOrder() { return displayOrder; }
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
}
