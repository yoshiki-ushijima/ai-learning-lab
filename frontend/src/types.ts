export type UserRole = 'EMPLOYEE' | 'MANAGER' | 'ADMIN';
export type ApprovalStatus = 'DRAFT' | 'PENDING' | 'REJECTED' | 'APPROVED';
export type HolidayType = 'WORKDAY' | 'HOLIDAY' | 'PAID_LEAVE' | 'AM_OFF' | 'PM_OFF';

export interface AuthUser {
  userId: string;
  employeeId: string;
  loginId: string;
  userName: string;
  role: UserRole;
  groupId?: string | null;
  groupName?: string | null;
  breakTypeId?: string | null;
  breakTypeName?: string | null;
  workTimeTypeId?: string | null;
  workTimeTypeName?: string | null;
}

export interface OptionItem { id: string; name: string }
export interface HolidayOption extends OptionItem {
  requiresWorkTime: boolean;
  allowsWorkItems: boolean;
}

export interface MasterData {
  projects: OptionItem[];
  workCategories: OptionItem[];
  holidayTypes: HolidayOption[];
}

export interface WorkItem {
  workItemId?: string;
  projectId: string;
  projectName?: string;
  workCategoryId: string;
  workCategoryName?: string;
  workMinutes: number;
  displayOrder: number;
}

export interface DailyReport {
  reportId: string;
  employeeUserId: string;
  employeeId: string;
  employeeName: string;
  groupId: string;
  groupName: string;
  reportDate: string;
  holidayType: HolidayType;
  holidayTypeName?: string;
  breakTypeId?: string | null;
  breakTypeName?: string | null;
  workTimeTypeId?: string | null;
  workTimeTypeName?: string | null;
  startTime?: string | null;
  endTime?: string | null;
  startTimeMinutes?: number | null;
  endTimeMinutes?: number | null;
  breakMinutes: number;
  workMinutes: number;
  regularWorkMinutes: number;
  overtimeWorkMinutes: number;
  nightWorkMinutes: number;
  remarks: string;
  approvalStatus: ApprovalStatus;
  submittedAt?: string | null;
  approverName?: string | null;
  approvedAt?: string | null;
  rejectorName?: string | null;
  rejectedAt?: string | null;
  rejectComment?: string | null;
  workItems: WorkItem[];
}

export interface ReportSummary extends Omit<DailyReport, 'workItems'> {
  workItems?: WorkItem[];
}

export interface SearchOptions {
  groups: OptionItem[];
  employees: OptionItem[];
}

export interface SearchCriteria {
  month: string;
  from: string;
  to: string;
  employeeId: string;
  groupId: string;
  status: ApprovalStatus | '';
  holidayType: HolidayType | '';
}

export interface ReportSave {
  reportDate: string;
  holidayType: HolidayType;
  startTime: string | null;
  endTime: string | null;
  remarks: string;
  workItems: Array<{
    projectId: string;
    workCategoryId: string;
    workMinutes: number;
  }>;
}

export interface ApiErrorBody {
  code: string;
  message: string;
  fields?: Record<string, string>;
  errors?: Array<{ field: string; message: string }>;
}
