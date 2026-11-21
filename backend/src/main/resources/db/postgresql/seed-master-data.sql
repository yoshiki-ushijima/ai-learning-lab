INSERT INTO projects (project_id, project_name, display_order, enabled)
VALUES ('PROJECT-001', 'サンプル案件', 1, TRUE)
ON CONFLICT (project_id) DO NOTHING;

INSERT INTO work_categories (work_category_id, work_category_name, display_order, enabled)
VALUES ('CATEGORY-001', '開発', 1, TRUE)
ON CONFLICT (work_category_id) DO NOTHING;

INSERT INTO holiday_types (
    holiday_type,
    holiday_type_name,
    requires_work_time,
    allows_work_items,
    display_order,
    enabled
)
VALUES
    ('WORKDAY', '通常勤務', TRUE, TRUE, 1, TRUE),
    ('HOLIDAY', '休日', FALSE, TRUE, 2, TRUE),
    ('PAID_LEAVE', '有給休暇', FALSE, FALSE, 3, TRUE),
    ('AM_OFF', '午前休', TRUE, TRUE, 4, TRUE),
    ('PM_OFF', '午後休', TRUE, TRUE, 5, TRUE)
ON CONFLICT (holiday_type) DO NOTHING;

INSERT INTO break_types (break_type_id, break_type_name, display_order, enabled)
VALUES ('BREAK-001', '標準休憩', 1, TRUE)
ON CONFLICT (break_type_id) DO NOTHING;

INSERT INTO break_type_periods (
    break_type_id,
    start_minutes,
    end_minutes,
    display_order
)
VALUES ('BREAK-001', 720, 780, 1)
ON CONFLICT (break_type_id, display_order) DO NOTHING;

INSERT INTO work_time_types (
    work_time_type_id,
    work_time_type_name,
    regular_start_minutes,
    regular_end_minutes,
    night_start_minutes,
    night_end_minutes,
    display_order,
    enabled
)
VALUES ('WORKTIME-001', '標準勤務', 540, 1080, 1320, 300, 1, TRUE)
ON CONFLICT (work_time_type_id) DO NOTHING;
