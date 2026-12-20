package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
/** 管理者とグループの権限を識別する複合IDです。 */
public class ManagerGroupPermissionId implements Serializable {
  @Column(name = "manager_user_id", nullable = false, length = 20)
  private String managerUserId;
  @Column(name = "group_id", nullable = false, length = 20)
  private String groupId;
  /** 管理者の利用者IDを取得します。 */
  public String getManagerUserId() { return managerUserId; }
  /** 管理者の利用者IDを設定します。 */
  public void setManagerUserId(String managerUserId) { this.managerUserId = managerUserId; }
  /** グループIDを取得します。 */
  public String getGroupId() { return groupId; }
  /** グループIDを設定します。 */
  public void setGroupId(String groupId) { this.groupId = groupId; }

  @Override
  /** 複合IDの同値性を判定します。 */
  public boolean equals(Object o) {
    if (this == o) { return true; }
    if (!(o instanceof ManagerGroupPermissionId that)) { return false; }
    return Objects.equals(managerUserId, that.managerUserId) && Objects.equals(groupId, that.groupId);
  }

  @Override
  /** 複合IDのハッシュ値を返します。 */
  public int hashCode() {
    return Objects.hash(managerUserId, groupId);
  }
}
