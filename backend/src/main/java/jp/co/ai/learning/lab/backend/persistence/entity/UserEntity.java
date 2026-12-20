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
/** 利用者の永続化データを表します。 */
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

  /** 利用者IDを取得します。 */
  public String getUserId() { return userId; }
  /** 利用者IDを設定します。 */
  public void setUserId(String userId) { this.userId = userId; }
  /** 社員IDを取得します。 */
  public String getEmployeeId() { return employeeId; }
  /** 社員IDを設定します。 */
  public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
  /** ログインIDを取得します。 */
  public String getLoginId() { return loginId; }
  /** ログインIDを設定します。 */
  public void setLoginId(String loginId) { this.loginId = loginId; }
  /** パスワードハッシュを取得します。 */
  public String getPasswordHash() { return passwordHash; }
  /** パスワードハッシュを設定します。 */
  public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
  /** 利用者名を取得します。 */
  public String getUserName() { return userName; }
  /** 利用者名を設定します。 */
  public void setUserName(String userName) { this.userName = userName; }
  /** 利用者権限を取得します。 */
  public UserRole getUserRole() { return userRole; }
  /** 利用者権限を設定します。 */
  public void setUserRole(UserRole userRole) { this.userRole = userRole; }
  /** グループIDを取得します。 */
  public String getGroupId() { return groupId; }
  /** グループIDを設定します。 */
  public void setGroupId(String groupId) { this.groupId = groupId; }
  /** グループ名を取得します。 */
  public String getGroupName() { return groupName; }
  /** グループ名を設定します。 */
  public void setGroupName(String groupName) { this.groupName = groupName; }
  /** 休憩種別IDを取得します。 */
  public String getBreakTypeId() { return breakTypeId; }
  /** 休憩種別IDを設定します。 */
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  /** 休憩種別名を取得します。 */
  public String getBreakTypeName() { return breakTypeName; }
  /** 休憩種別名を設定します。 */
  public void setBreakTypeName(String breakTypeName) { this.breakTypeName = breakTypeName; }
  /** 勤務時間種別IDを取得します。 */
  public String getWorkTimeTypeId() { return workTimeTypeId; }
  /** 勤務時間種別IDを設定します。 */
  public void setWorkTimeTypeId(String workTimeTypeId) { this.workTimeTypeId = workTimeTypeId; }
  /** 勤務時間種別名を取得します。 */
  public String getWorkTimeTypeName() { return workTimeTypeName; }
  /** 勤務時間種別名を設定します。 */
  public void setWorkTimeTypeName(String workTimeTypeName) { this.workTimeTypeName = workTimeTypeName; }
  /** 作成日時を取得します。 */
  public OffsetDateTime getCreatedAt() { return createdAt; }
  /** 作成日時を設定します。 */
  public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
  /** 更新日時を取得します。 */
  public OffsetDateTime getUpdatedAt() { return updatedAt; }
  /** 更新日時を設定します。 */
  public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
