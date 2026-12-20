package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ManagerGroupPermissionId implements Serializable {
  @Column(name = "manager_user_id", nullable = false, length = 20)
  private String managerUserId;
  @Column(name = "group_id", nullable = false, length = 20)
  private String groupId;
  public String getManagerUserId() { return managerUserId; }
  public void setManagerUserId(String managerUserId) { this.managerUserId = managerUserId; }
  public String getGroupId() { return groupId; }
  public void setGroupId(String groupId) { this.groupId = groupId; }

  @Override
  public boolean equals(Object o) {
    if (this == o) { return true; }
    if (!(o instanceof ManagerGroupPermissionId that)) { return false; }
    return Objects.equals(managerUserId, that.managerUserId) && Objects.equals(groupId, that.groupId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(managerUserId, groupId);
  }
}
