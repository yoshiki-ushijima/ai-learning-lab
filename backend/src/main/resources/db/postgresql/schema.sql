CREATE TABLE IF NOT EXISTS projects (
  project_id VARCHAR(20) PRIMARY KEY,
  project_name VARCHAR(120) NOT NULL UNIQUE,
  display_order INTEGER NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS work_categories (
  work_category_id VARCHAR(20) PRIMARY KEY,
  work_category_name VARCHAR(120) NOT NULL UNIQUE,
  display_order INTEGER NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS holiday_types (
  holiday_type VARCHAR(20) PRIMARY KEY,
  holiday_type_name VARCHAR(120) NOT NULL,
  requires_work_time BOOLEAN NOT NULL,
  allows_work_items BOOLEAN NOT NULL,
  display_order INTEGER NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS break_types (
  break_type_id VARCHAR(20) PRIMARY KEY,
  break_type_name VARCHAR(120) NOT NULL UNIQUE,
  display_order INTEGER NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS work_time_types (
  work_time_type_id VARCHAR(20) PRIMARY KEY,
  work_time_type_name VARCHAR(120) NOT NULL,
  regular_start_minutes INTEGER NOT NULL,
  regular_end_minutes INTEGER NOT NULL,
  night_start_minutes INTEGER NOT NULL,
  night_end_minutes INTEGER NOT NULL,
  display_order INTEGER NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT ck_work_time_types_regular CHECK (regular_end_minutes > regular_start_minutes)
);

CREATE TABLE IF NOT EXISTS users (
  user_id VARCHAR(20) PRIMARY KEY,
  employee_id VARCHAR(20) NOT NULL UNIQUE,
  login_id VARCHAR(80) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  user_name VARCHAR(120) NOT NULL,
  user_role VARCHAR(20) NOT NULL,
  group_id VARCHAR(20),
  group_name VARCHAR(120),
  break_type_id VARCHAR(20),
  break_type_name VARCHAR(120),
  work_time_type_id VARCHAR(20),
  work_time_type_name VARCHAR(120),
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT ck_users_role CHECK (user_role IN ('EMPLOYEE', 'MANAGER', 'ADMIN'))
);

CREATE TABLE IF NOT EXISTS break_type_periods (
  break_type_id VARCHAR(20) NOT NULL,
  start_minutes INTEGER NOT NULL CHECK (start_minutes BETWEEN 0 AND 1439),
  end_minutes INTEGER NOT NULL CHECK (end_minutes BETWEEN 1 AND 1440),
  display_order INTEGER NOT NULL,
  CONSTRAINT pk_break_type_periods PRIMARY KEY (break_type_id, display_order),
  CONSTRAINT fk_break_type_periods_type FOREIGN KEY (break_type_id) REFERENCES break_types (break_type_id),
  CONSTRAINT ck_break_type_periods_order CHECK (end_minutes > start_minutes)
);

CREATE TABLE IF NOT EXISTS daily_reports (
  report_id VARCHAR(40) PRIMARY KEY,
  employee_user_id VARCHAR(20) NOT NULL,
  employee_id VARCHAR(20) NOT NULL,
  employee_name VARCHAR(120) NOT NULL,
  group_id VARCHAR(20) NOT NULL,
  group_name VARCHAR(120) NOT NULL,
  report_date DATE NOT NULL,
  holiday_type VARCHAR(20) NOT NULL,
  break_type_id VARCHAR(20),
  break_type_name VARCHAR(120),
  work_time_type_id VARCHAR(20),
  work_time_type_name VARCHAR(120),
  start_time_minutes INTEGER,
  end_time_minutes INTEGER,
  break_minutes INTEGER,
  work_minutes INTEGER,
  regular_work_minutes INTEGER,
  overtime_work_minutes INTEGER,
  night_work_minutes INTEGER,
  remarks VARCHAR(1000),
  approval_status VARCHAR(20) NOT NULL,
  submitted_at TIMESTAMPTZ,
  approver_user_id VARCHAR(20),
  approver_name VARCHAR(120),
  approved_at TIMESTAMPTZ,
  rejector_user_id VARCHAR(20),
  rejector_name VARCHAR(120),
  rejected_at TIMESTAMPTZ,
  reject_comment VARCHAR(1000),
  CONSTRAINT uq_daily_reports_employee_date UNIQUE (employee_user_id, report_date),
  CONSTRAINT fk_daily_reports_employee FOREIGN KEY (employee_user_id) REFERENCES users (user_id),
  CONSTRAINT fk_daily_reports_holiday_type FOREIGN KEY (holiday_type) REFERENCES holiday_types (holiday_type),
  CONSTRAINT fk_daily_reports_break_type FOREIGN KEY (break_type_id) REFERENCES break_types (break_type_id),
  CONSTRAINT fk_daily_reports_work_time_type FOREIGN KEY (work_time_type_id) REFERENCES work_time_types (work_time_type_id),
  CONSTRAINT ck_daily_reports_status CHECK (approval_status IN ('DRAFT', 'PENDING', 'REJECTED', 'APPROVED')),
  CONSTRAINT ck_daily_reports_time_order CHECK (
    start_time_minutes IS NULL OR end_time_minutes IS NULL OR end_time_minutes > start_time_minutes
  )
);

CREATE TABLE IF NOT EXISTS daily_report_work_items (
  work_item_id VARCHAR(40) PRIMARY KEY,
  report_id VARCHAR(40) NOT NULL,
  project_id VARCHAR(20) NOT NULL,
  work_category_id VARCHAR(20) NOT NULL,
  work_minutes INTEGER NOT NULL,
  display_order INTEGER NOT NULL,
  CONSTRAINT fk_daily_report_items_report FOREIGN KEY (report_id) REFERENCES daily_reports (report_id) ON DELETE CASCADE,
  CONSTRAINT fk_daily_report_items_project FOREIGN KEY (project_id) REFERENCES projects (project_id),
  CONSTRAINT fk_daily_report_items_category FOREIGN KEY (work_category_id) REFERENCES work_categories (work_category_id),
  CONSTRAINT ck_daily_report_items_minutes CHECK (work_minutes >= 1)
);

CREATE TABLE IF NOT EXISTS manager_group_permissions (
  manager_user_id VARCHAR(20) NOT NULL,
  group_id VARCHAR(20) NOT NULL,
  CONSTRAINT pk_manager_group_permissions PRIMARY KEY (manager_user_id, group_id),
  CONSTRAINT fk_manager_group_permissions_user FOREIGN KEY (manager_user_id) REFERENCES users (user_id)
);

CREATE INDEX IF NOT EXISTS ix_daily_reports_calendar
  ON daily_reports (report_date, employee_user_id, group_id, approval_status, holiday_type);
CREATE INDEX IF NOT EXISTS ix_daily_report_items_report
  ON daily_report_work_items (report_id);
