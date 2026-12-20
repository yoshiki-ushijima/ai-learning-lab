package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import jp.co.ai.learning.lab.backend.domain.UserRole;

@Entity
@Table(name = "users")
public class UserEntity {

  @Id
  @Column(name = "user_id", nullable = false, length = 20)
  private String userId;

  @Column(name = "employee_id", nullable = false, length = 20, unique = true)
  private String employeeId;

  @Column(name = "login_id", nullable = false, length = 80, unique = true)
  private String loginId;

  @Column(name = "password_hash", nullable = false, length = 100)
  private String passwordHash;

  @Column(name = "user_name", nullable = false, length = 120)
  private String userName;

  @Enumerated(EnumType.STRING)
  @Column(name = "user_role", nullable = false, length = 20)
  private UserRole userRole;

  @Column(name = "group_id", length = 20)
  private String groupId;

  @Column(name = "group_name", length = 120)
  private String groupName;

  @Column(name = "break_type_id", length = 20)
  private String breakTypeId;

  @Column(name = "break_type_name", length = 120)
  private String breakTypeName;

  @Column(name = "work_time_type_id", length = 20)
  private String workTimeTypeId;

  @Column(name = "work_time_type_name", length = 120)
  private String workTimeTypeName;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;

  public String getUserId() { return userId; }
  public void setUserId(String userId) { this.userId = userId; }
  public String getEmployeeId() { return employeeId; }
  public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
  public String getLoginId() { return loginId; }
  public void setLoginId(String loginId) { this.loginId = loginId; }
  public String getPasswordHash() { return passwordHash; }
  public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
  public String getUserName() { return userName; }
  public void setUserName(String userName) { this.userName = userName; }
  public UserRole getUserRole() { return userRole; }
  public void setUserRole(UserRole userRole) { this.userRole = userRole; }
  public String getGroupId() { return groupId; }
  public void setGroupId(String groupId) { this.groupId = groupId; }
  public String getGroupName() { return groupName; }
  public void setGroupName(String groupName) { this.groupName = groupName; }
  public String getBreakTypeId() { return breakTypeId; }
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  public String getBreakTypeName() { return breakTypeName; }
  public void setBreakTypeName(String breakTypeName) { this.breakTypeName = breakTypeName; }
  public String getWorkTimeTypeId() { return workTimeTypeId; }
  public void setWorkTimeTypeId(String workTimeTypeId) { this.workTimeTypeId = workTimeTypeId; }
  public String getWorkTimeTypeName() { return workTimeTypeName; }
  public void setWorkTimeTypeName(String workTimeTypeName) { this.workTimeTypeName = workTimeTypeName; }
  public OffsetDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
  public OffsetDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
