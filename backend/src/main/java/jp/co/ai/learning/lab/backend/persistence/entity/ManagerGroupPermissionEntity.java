package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "manager_group_permissions")
public class ManagerGroupPermissionEntity {
  @EmbeddedId
  private ManagerGroupPermissionId id;
  public ManagerGroupPermissionId getId() { return id; }
  public void setId(ManagerGroupPermissionId id) { this.id = id; }
}
