package jp.co.ai.learning.lab.backend.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import jp.co.ai.learning.lab.backend.domain.ApprovalStatus;

@Entity
@Table(name = "daily_reports")
/** 日報の永続化データを表します。 */
public class DailyReportEntity {
  @Id
  @Column(name = "report_id", nullable = false, length = 40)
  private String reportId;
  @Column(name = "employee_user_id", nullable = false, length = 20)
  private String employeeUserId;
  @Column(name = "employee_id", nullable = false, length = 20)
  private String employeeId;
  @Column(name = "employee_name", nullable = false, length = 120)
  private String employeeName;
  @Column(name = "group_id", nullable = false, length = 20)
  private String groupId;
  @Column(name = "group_name", nullable = false, length = 120)
  private String groupName;
  @Column(name = "report_date", nullable = false)
  private LocalDate reportDate;
  @Column(name = "holiday_type", nullable = false, length = 20)
  private String holidayType;
  @Column(name = "break_type_id", length = 20)
  private String breakTypeId;
  @Column(name = "break_type_name", length = 120)
  private String breakTypeName;
  @Column(name = "work_time_type_id", length = 20)
  private String workTimeTypeId;
  @Column(name = "work_time_type_name", length = 120)
  private String workTimeTypeName;
  @Column(name = "start_time_minutes")
  private Integer startTimeMinutes;
  @Column(name = "end_time_minutes")
  private Integer endTimeMinutes;
  @Column(name = "break_minutes")
  private Integer breakMinutes;
  @Column(name = "work_minutes")
  private Integer workMinutes;
  @Column(name = "regular_work_minutes")
  private Integer regularWorkMinutes;
  @Column(name = "overtime_work_minutes")
  private Integer overtimeWorkMinutes;
  @Column(name = "night_work_minutes")
  private Integer nightWorkMinutes;
  @Column(name = "remarks", length = 1000)
  private String remarks;
  @Enumerated(EnumType.STRING)
  @Column(name = "approval_status", nullable = false, length = 20)
  private ApprovalStatus approvalStatus;
  @Column(name = "submitted_at")
  private OffsetDateTime submittedAt;
  @Column(name = "approver_user_id", length = 20)
  private String approverUserId;
  @Column(name = "approver_name", length = 120)
  private String approverName;
  @Column(name = "approved_at")
  private OffsetDateTime approvedAt;
  @Column(name = "rejector_user_id", length = 20)
  private String rejectorUserId;
  @Column(name = "rejector_name", length = 120)
  private String rejectorName;
  @Column(name = "rejected_at")
  private OffsetDateTime rejectedAt;
  @Column(name = "reject_comment", length = 1000)
  private String rejectComment;

  /** 日報IDを取得します。 */
  public String getReportId() { return reportId; }
  /** 日報IDを設定します。 */
  public void setReportId(String reportId) { this.reportId = reportId; }
  /** 社員の利用者IDを取得します。 */
  public String getEmployeeUserId() { return employeeUserId; }
  /** 社員の利用者IDを設定します。 */
  public void setEmployeeUserId(String employeeUserId) { this.employeeUserId = employeeUserId; }
  /** 社員IDを取得します。 */
  public String getEmployeeId() { return employeeId; }
  /** 社員IDを設定します。 */
  public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
  /** 社員名を取得します。 */
  public String getEmployeeName() { return employeeName; }
  /** 社員名を設定します。 */
  public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
  /** グループIDを取得します。 */
  public String getGroupId() { return groupId; }
  /** グループIDを設定します。 */
  public void setGroupId(String groupId) { this.groupId = groupId; }
  /** グループ名を取得します。 */
  public String getGroupName() { return groupName; }
  /** グループ名を設定します。 */
  public void setGroupName(String groupName) { this.groupName = groupName; }
  /** 日報日を取得します。 */
  public LocalDate getReportDate() { return reportDate; }
  /** 日報日を設定します。 */
  public void setReportDate(LocalDate reportDate) { this.reportDate = reportDate; }
  /** 休日種別を取得します。 */
  public String getHolidayType() { return holidayType; }
  /** 休日種別を設定します。 */
  public void setHolidayType(String holidayType) { this.holidayType = holidayType; }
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
  /** 開始時刻（分）を取得します。 */
  public Integer getStartTimeMinutes() { return startTimeMinutes; }
  /** 開始時刻（分）を設定します。 */
  public void setStartTimeMinutes(Integer startTimeMinutes) { this.startTimeMinutes = startTimeMinutes; }
  /** 終了時刻（分）を取得します。 */
  public Integer getEndTimeMinutes() { return endTimeMinutes; }
  /** 終了時刻（分）を設定します。 */
  public void setEndTimeMinutes(Integer endTimeMinutes) { this.endTimeMinutes = endTimeMinutes; }
  /** 休憩時間（分）を取得します。 */
  public Integer getBreakMinutes() { return breakMinutes; }
  /** 休憩時間（分）を設定します。 */
  public void setBreakMinutes(Integer breakMinutes) { this.breakMinutes = breakMinutes; }
  /** 勤務時間（分）を取得します。 */
  public Integer getWorkMinutes() { return workMinutes; }
  /** 勤務時間（分）を設定します。 */
  public void setWorkMinutes(Integer workMinutes) { this.workMinutes = workMinutes; }
  /** 通常勤務時間（分）を取得します。 */
  public Integer getRegularWorkMinutes() { return regularWorkMinutes; }
  /** 通常勤務時間（分）を設定します。 */
  public void setRegularWorkMinutes(Integer regularWorkMinutes) { this.regularWorkMinutes = regularWorkMinutes; }
  /** 時間外勤務時間（分）を取得します。 */
  public Integer getOvertimeWorkMinutes() { return overtimeWorkMinutes; }
  /** 時間外勤務時間（分）を設定します。 */
  public void setOvertimeWorkMinutes(Integer overtimeWorkMinutes) { this.overtimeWorkMinutes = overtimeWorkMinutes; }
  /** 深夜勤務時間（分）を取得します。 */
  public Integer getNightWorkMinutes() { return nightWorkMinutes; }
  /** 深夜勤務時間（分）を設定します。 */
  public void setNightWorkMinutes(Integer nightWorkMinutes) { this.nightWorkMinutes = nightWorkMinutes; }
  /** 備考を取得します。 */
  public String getRemarks() { return remarks; }
  /** 備考を設定します。 */
  public void setRemarks(String remarks) { this.remarks = remarks; }
  /** 承認状態を取得します。 */
  public ApprovalStatus getApprovalStatus() { return approvalStatus; }
  /** 承認状態を設定します。 */
  public void setApprovalStatus(ApprovalStatus approvalStatus) { this.approvalStatus = approvalStatus; }
  /** 申請日時を取得します。 */
  public OffsetDateTime getSubmittedAt() { return submittedAt; }
  /** 申請日時を設定します。 */
  public void setSubmittedAt(OffsetDateTime submittedAt) { this.submittedAt = submittedAt; }
  /** 承認者の利用者IDを取得します。 */
  public String getApproverUserId() { return approverUserId; }
  /** 承認者の利用者IDを設定します。 */
  public void setApproverUserId(String approverUserId) { this.approverUserId = approverUserId; }
  /** 承認者名を取得します。 */
  public String getApproverName() { return approverName; }
  /** 承認者名を設定します。 */
  public void setApproverName(String approverName) { this.approverName = approverName; }
  /** 承認日時を取得します。 */
  public OffsetDateTime getApprovedAt() { return approvedAt; }
  /** 承認日時を設定します。 */
  public void setApprovedAt(OffsetDateTime approvedAt) { this.approvedAt = approvedAt; }
  /** 差戻し者の利用者IDを取得します。 */
  public String getRejectorUserId() { return rejectorUserId; }
  /** 差戻し者の利用者IDを設定します。 */
  public void setRejectorUserId(String rejectorUserId) { this.rejectorUserId = rejectorUserId; }
  /** 差戻し者名を取得します。 */
  public String getRejectorName() { return rejectorName; }
  /** 差戻し者名を設定します。 */
  public void setRejectorName(String rejectorName) { this.rejectorName = rejectorName; }
  /** 差戻し日時を取得します。 */
  public OffsetDateTime getRejectedAt() { return rejectedAt; }
  /** 差戻し日時を設定します。 */
  public void setRejectedAt(OffsetDateTime rejectedAt) { this.rejectedAt = rejectedAt; }
  /** 差戻しコメントを取得します。 */
  public String getRejectComment() { return rejectComment; }
  /** 差戻しコメントを設定します。 */
  public void setRejectComment(String rejectComment) { this.rejectComment = rejectComment; }
}
