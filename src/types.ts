export type UserRole = "EMPLOYEE" | "MANAGER" | "ADMIN";

export type ApprovalStatus = "DRAFT" | "PENDING" | "REJECTED" | "APPROVED";

export type HolidayTypeCode =
  | "WORKDAY"
  | "HOLIDAY"
  | "PAID_LEAVE"
  | "AM_OFF"
  | "PM_OFF";

export interface User {
  userId: string;
  employeeId: string;
  userName: string;
  role: UserRole;
  groupId: string | null;
  groupName: string | null;
  breakTypeId: string | null;
  breakTypeName: string | null;
  workTimeTypeId: string | null;
  workTimeTypeName: string | null;
}

export interface ManagedUser {
  userId: string;
  employeeId: string;
  loginId: string;
  userName: string;
  role: UserRole;
  groupId: string | null;
  groupName: string | null;
  breakTypeId: string | null;
  breakTypeName: string | null;
  workTimeTypeId: string | null;
  workTimeTypeName: string | null;
  managerGroupIds: string[];
  createdAt: string;
  updatedAt: string;
}

export interface CreateManagedUserInput {
  employeeId: string;
  loginId: string;
  userName: string;
  role: UserRole;
  password: string;
  groupId: string | null;
  groupName: string | null;
  breakTypeId: string | null;
  workTimeTypeId: string | null;
  managerGroupIds: string[];
}

export interface MasterOption {
  id: string;
  name: string;
  displayOrder: number;
}

export interface HolidayType extends MasterOption {
  code: HolidayTypeCode;
  requiresWorkTime: boolean;
  allowsWorkItems: boolean;
  enabled: boolean;
}

export interface BreakPeriod {
  startMinutes: number;
  endMinutes: number;
  displayOrder?: number;
}

export interface BreakType extends MasterOption {
  enabled: boolean;
  periods: BreakPeriod[];
}

export interface WorkTimeType extends MasterOption {
  enabled: boolean;
  regularStartMinutes: number;
  regularEndMinutes: number;
  nightStartMinutes: number;
  nightEndMinutes: number;
}

export interface EmployeeOption {
  userId: string;
  employeeId: string;
  name: string;
  groupId: string;
  groupName: string;
}

export interface GroupOption {
  id: string;
  name: string;
}

export interface MasterData {
  projects: MasterOption[];
  workCategories: MasterOption[];
  holidayTypes: HolidayType[];
  breakTypes: BreakType[];
  workTimeTypes: WorkTimeType[];
  employees: EmployeeOption[];
  groups: GroupOption[];
}

export interface WorkItemInput {
  projectId: string;
  workCategoryId: string;
  workMinutes: number;
}

export interface WorkItem extends WorkItemInput {
  workItemId: string;
  projectName: string;
  workCategoryName: string;
  displayOrder: number;
}

export interface ReportInput {
  reportDate: string;
  holidayType: HolidayTypeCode;
  startTime: string | null;
  endTime: string | null;
  remarks: string | null;
  workItems: WorkItemInput[];
}

export interface ReportSummary {
  reportId: string;
  employeeUserId: string;
  employeeId: string;
  employeeName: string;
  groupId: string;
  groupName: string;
  reportDate: string;
  holidayType: HolidayTypeCode;
  holidayTypeName: string;
  workMinutes: number | null;
  totalWorkItemMinutes: number;
  approvalStatus: ApprovalStatus;
  submittedAt: string | null;
  approverName: string | null;
  approvedAt: string | null;
}

export interface ReportDetail extends ReportSummary {
  breakTypeId: string | null;
  breakTypeName: string | null;
  workTimeTypeId: string | null;
  workTimeTypeName: string | null;
  startTime: string | null;
  endTime: string | null;
  breakMinutes: number | null;
  regularWorkMinutes: number | null;
  overtimeWorkMinutes: number | null;
  nightWorkMinutes: number | null;
  remarks: string | null;
  rejectorName: string | null;
  rejectedAt: string | null;
  rejectComment: string | null;
  workItems: WorkItem[];
}

export interface ReportSearchCriteria {
  month: string;
  from: string;
  to: string;
  employeeId: string;
  groupId: string;
  approvalStatus: ApprovalStatus | "";
  holidayType: HolidayTypeCode | "";
}

export interface ApiErrorBody {
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
}

export interface TimeBreakdown {
  breakMinutes: number;
  workMinutes: number;
  regularWorkMinutes: number;
  overtimeWorkMinutes: number;
  nightWorkMinutes: number;
}
