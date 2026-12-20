package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "manager_group_permissions")
/** 管理者のグループ閲覧権限の永続化データを表します。 */
public class ManagerGroupPermissionEntity {
  @EmbeddedId
  private ManagerGroupPermissionId id;
  /** IDを取得します。 */
  public ManagerGroupPermissionId getId() { return id; }
  /** IDを設定します。 */
  public void setId(ManagerGroupPermissionId id) { this.id = id; }
}
