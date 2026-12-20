INSERT INTO users (
  user_id, employee_id, login_id, password_hash, user_name, user_role, group_id, group_name,
  break_type_id, break_type_name, work_time_type_id, work_time_type_name, created_at, updated_at
) VALUES
(
  'USER-EMP-001', 'EMP001', 'employee001',
  '$2a$10$7EqJtq98hPqEX7fNZaFWoOHiwA4lPjk6HoydxHDBPPfQtbDNRsTaW',
  '社員サンプル', 'EMPLOYEE', 'GROUP-001', '第一開発グループ',
  'BREAK-001', '標準休憩', 'WORKTIME-001', '標準勤務', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),
(
  'USER-MGR-001', 'MGR001', 'manager001',
  '$2a$10$7EqJtq98hPqEX7fNZaFWoOHiwA4lPjk6HoydxHDBPPfQtbDNRsTaW',
  '上長サンプル', 'MANAGER', 'GROUP-MGR', '管理グループ',
  NULL, NULL, NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),
(
  'USER-ADM-001', 'ADM001', 'admin001',
  '$2a$10$7EqJtq98hPqEX7fNZaFWoOHiwA4lPjk6HoydxHDBPPfQtbDNRsTaW',
  '管理者サンプル', 'ADMIN', 'GROUP-ADM', '管理者グループ',
  NULL, NULL, NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
)
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO manager_group_permissions (manager_user_id, group_id) VALUES
('USER-MGR-001', 'GROUP-001')
ON CONFLICT (manager_user_id, group_id) DO NOTHING;

INSERT INTO daily_reports (
  report_id, employee_user_id, employee_id, employee_name, group_id, group_name, report_date,
  holiday_type, break_type_id, break_type_name, work_time_type_id, work_time_type_name,
  start_time_minutes, end_time_minutes, break_minutes, work_minutes,
  regular_work_minutes, overtime_work_minutes, night_work_minutes,
  remarks, approval_status
) VALUES
(
  'REPORT-20260601-EMP001', 'USER-EMP-001', 'EMP001', '社員サンプル', 'GROUP-001', '第一開発グループ',
  DATE '2026-06-01', 'WORKDAY', 'BREAK-001', '標準休憩', 'WORKTIME-001', '標準勤務',
  540, 1080, 60, 480, 480, 0, 0, '初期データ', 'DRAFT'
)
ON CONFLICT (report_id) DO NOTHING;

INSERT INTO daily_report_work_items (
  work_item_id, report_id, project_id, work_category_id, work_minutes, display_order
) VALUES
('WORKITEM-20260601-1', 'REPORT-20260601-EMP001', 'PROJECT-001', 'CATEGORY-001', 480, 1)
ON CONFLICT (work_item_id) DO NOTHING;
