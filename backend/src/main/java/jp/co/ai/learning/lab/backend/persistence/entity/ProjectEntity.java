package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "projects")
/** プロジェクトの永続化データを表します。 */
public class ProjectEntity {
  @Id
  @Column(name = "project_id", nullable = false, length = 20)
  private String projectId;
  @Column(name = "project_name", nullable = false, length = 120)
  private String projectName;
  @Column(name = "display_order", nullable = false)
  private Integer displayOrder;
  @Column(name = "enabled", nullable = false)
  private boolean enabled;
  /** プロジェクトIDを取得します。 */
  public String getProjectId() { return projectId; }
  /** プロジェクトIDを設定します。 */
  public void setProjectId(String projectId) { this.projectId = projectId; }
  /** プロジェクト名を取得します。 */
  public String getProjectName() { return projectName; }
  /** プロジェクト名を設定します。 */
  public void setProjectName(String projectName) { this.projectName = projectName; }
  /** 表示順を取得します。 */
  public Integer getDisplayOrder() { return displayOrder; }
  /** 表示順を設定します。 */
  public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
  /** isEnabled処理を実行します。 */
  public boolean isEnabled() { return enabled; }
  /** 有効状態を設定します。 */
  public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
