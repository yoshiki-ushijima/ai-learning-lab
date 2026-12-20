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

  public String getReportId() { return reportId; }
  public void setReportId(String reportId) { this.reportId = reportId; }
  public String getEmployeeUserId() { return employeeUserId; }
  public void setEmployeeUserId(String employeeUserId) { this.employeeUserId = employeeUserId; }
  public String getEmployeeId() { return employeeId; }
  public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
  public String getEmployeeName() { return employeeName; }
  public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
  public String getGroupId() { return groupId; }
  public void setGroupId(String groupId) { this.groupId = groupId; }
  public String getGroupName() { return groupName; }
  public void setGroupName(String groupName) { this.groupName = groupName; }
  public LocalDate getReportDate() { return reportDate; }
  public void setReportDate(LocalDate reportDate) { this.reportDate = reportDate; }
  public String getHolidayType() { return holidayType; }
  public void setHolidayType(String holidayType) { this.holidayType = holidayType; }
  public String getBreakTypeId() { return breakTypeId; }
  public void setBreakTypeId(String breakTypeId) { this.breakTypeId = breakTypeId; }
  public String getBreakTypeName() { return breakTypeName; }
  public void setBreakTypeName(String breakTypeName) { this.breakTypeName = breakTypeName; }
  public String getWorkTimeTypeId() { return workTimeTypeId; }
  public void setWorkTimeTypeId(String workTimeTypeId) { this.workTimeTypeId = workTimeTypeId; }
  public String getWorkTimeTypeName() { return workTimeTypeName; }
  public void setWorkTimeTypeName(String workTimeTypeName) { this.workTimeTypeName = workTimeTypeName; }
  public Integer getStartTimeMinutes() { return startTimeMinutes; }
  public void setStartTimeMinutes(Integer startTimeMinutes) { this.startTimeMinutes = startTimeMinutes; }
  public Integer getEndTimeMinutes() { return endTimeMinutes; }
  public void setEndTimeMinutes(Integer endTimeMinutes) { this.endTimeMinutes = endTimeMinutes; }
  public Integer getBreakMinutes() { return breakMinutes; }
  public void setBreakMinutes(Integer breakMinutes) { this.breakMinutes = breakMinutes; }
  public Integer getWorkMinutes() { return workMinutes; }
  public void setWorkMinutes(Integer workMinutes) { this.workMinutes = workMinutes; }
  public Integer getRegularWorkMinutes() { return regularWorkMinutes; }
  public void setRegularWorkMinutes(Integer regularWorkMinutes) { this.regularWorkMinutes = regularWorkMinutes; }
  public Integer getOvertimeWorkMinutes() { return overtimeWorkMinutes; }
  public void setOvertimeWorkMinutes(Integer overtimeWorkMinutes) { this.overtimeWorkMinutes = overtimeWorkMinutes; }
  public Integer getNightWorkMinutes() { return nightWorkMinutes; }
  public void setNightWorkMinutes(Integer nightWorkMinutes) { this.nightWorkMinutes = nightWorkMinutes; }
  public String getRemarks() { return remarks; }
  public void setRemarks(String remarks) { this.remarks = remarks; }
  public ApprovalStatus getApprovalStatus() { return approvalStatus; }
  public void setApprovalStatus(ApprovalStatus approvalStatus) { this.approvalStatus = approvalStatus; }
  public OffsetDateTime getSubmittedAt() { return submittedAt; }
  public void setSubmittedAt(OffsetDateTime submittedAt) { this.submittedAt = submittedAt; }
  public String getApproverUserId() { return approverUserId; }
  public void setApproverUserId(String approverUserId) { this.approverUserId = approverUserId; }
  public String getApproverName() { return approverName; }
  public void setApproverName(String approverName) { this.approverName = approverName; }
  public OffsetDateTime getApprovedAt() { return approvedAt; }
  public void setApprovedAt(OffsetDateTime approvedAt) { this.approvedAt = approvedAt; }
  public String getRejectorUserId() { return rejectorUserId; }
  public void setRejectorUserId(String rejectorUserId) { this.rejectorUserId = rejectorUserId; }
  public String getRejectorName() { return rejectorName; }
  public void setRejectorName(String rejectorName) { this.rejectorName = rejectorName; }
  public OffsetDateTime getRejectedAt() { return rejectedAt; }
  public void setRejectedAt(OffsetDateTime rejectedAt) { this.rejectedAt = rejectedAt; }
  public String getRejectComment() { return rejectComment; }
  public void setRejectComment(String rejectComment) { this.rejectComment = rejectComment; }
}
