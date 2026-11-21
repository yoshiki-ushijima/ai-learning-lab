CREATE TABLE projects (
    project_id VARCHAR(20) NOT NULL,
    project_name VARCHAR(120) NOT NULL,
    display_order INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_projects PRIMARY KEY (project_id),
    CONSTRAINT uq_projects_name UNIQUE (project_name)
);

CREATE TABLE work_categories (
    work_category_id VARCHAR(20) NOT NULL,
    work_category_name VARCHAR(120) NOT NULL,
    display_order INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_work_categories PRIMARY KEY (work_category_id),
    CONSTRAINT uq_work_categories_name UNIQUE (work_category_name)
);

CREATE TABLE holiday_types (
    holiday_type VARCHAR(20) NOT NULL,
    holiday_type_name VARCHAR(120) NOT NULL,
    requires_work_time BOOLEAN NOT NULL,
    allows_work_items BOOLEAN NOT NULL,
    display_order INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_holiday_types PRIMARY KEY (holiday_type)
);

CREATE TABLE break_types (
    break_type_id VARCHAR(20) NOT NULL,
    break_type_name VARCHAR(120) NOT NULL,
    display_order INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_break_types PRIMARY KEY (break_type_id),
    CONSTRAINT uq_break_types_name UNIQUE (break_type_name)
);

CREATE TABLE break_type_periods (
    break_type_id VARCHAR(20) NOT NULL,
    start_minutes INTEGER NOT NULL,
    end_minutes INTEGER NOT NULL,
    display_order INTEGER NOT NULL,
    CONSTRAINT pk_break_type_periods PRIMARY KEY (break_type_id, display_order),
    CONSTRAINT fk_break_type_periods_type
        FOREIGN KEY (break_type_id) REFERENCES break_types (break_type_id),
    CONSTRAINT ck_break_period_start CHECK (start_minutes BETWEEN 0 AND 1439),
    CONSTRAINT ck_break_period_end CHECK (end_minutes BETWEEN 1 AND 1440),
    CONSTRAINT ck_break_period_order CHECK (end_minutes > start_minutes)
);

CREATE TABLE work_time_types (
    work_time_type_id VARCHAR(20) NOT NULL,
    work_time_type_name VARCHAR(120) NOT NULL,
    regular_start_minutes INTEGER NOT NULL,
    regular_end_minutes INTEGER NOT NULL,
    night_start_minutes INTEGER NOT NULL,
    night_end_minutes INTEGER NOT NULL,
    display_order INTEGER NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_work_time_types PRIMARY KEY (work_time_type_id),
    CONSTRAINT ck_work_time_regular CHECK (
        regular_start_minutes BETWEEN 0 AND 1439
        AND regular_end_minutes BETWEEN 1 AND 1440
        AND regular_end_minutes > regular_start_minutes
    ),
    CONSTRAINT ck_work_time_night CHECK (
        night_start_minutes BETWEEN 0 AND 1439
        AND night_end_minutes BETWEEN 0 AND 1439
    )
);

CREATE TABLE users (
    user_id VARCHAR(20) NOT NULL,
    employee_id VARCHAR(20) NOT NULL,
    login_id VARCHAR(80) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    user_name VARCHAR(120) NOT NULL,
    user_role VARCHAR(20) NOT NULL,
    group_id VARCHAR(20),
    group_name VARCHAR(120),
    break_type_id VARCHAR(20),
    break_type_name VARCHAR(120),
    work_time_type_id VARCHAR(20),
    work_time_type_name VARCHAR(120),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uq_users_employee_id UNIQUE (employee_id),
    CONSTRAINT uq_users_login_id UNIQUE (login_id),
    CONSTRAINT ck_users_role CHECK (user_role IN ('EMPLOYEE', 'MANAGER', 'ADMIN'))
);

CREATE TABLE manager_group_permissions (
    manager_user_id VARCHAR(20) NOT NULL,
    group_id VARCHAR(20) NOT NULL,
    CONSTRAINT pk_manager_group_permissions
        PRIMARY KEY (manager_user_id, group_id),
    CONSTRAINT fk_manager_group_permissions_user
        FOREIGN KEY (manager_user_id) REFERENCES users (user_id)
);

CREATE TABLE daily_reports (
    report_id VARCHAR(40) NOT NULL,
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
    submitted_at TIMESTAMP WITH TIME ZONE,
    approver_user_id VARCHAR(20),
    approver_name VARCHAR(120),
    approved_at TIMESTAMP WITH TIME ZONE,
    rejector_user_id VARCHAR(20),
    rejector_name VARCHAR(120),
    rejected_at TIMESTAMP WITH TIME ZONE,
    reject_comment VARCHAR(1000),
    CONSTRAINT pk_daily_reports PRIMARY KEY (report_id),
    CONSTRAINT uq_daily_reports_employee_date
        UNIQUE (employee_user_id, report_date),
    CONSTRAINT fk_daily_reports_employee
        FOREIGN KEY (employee_user_id) REFERENCES users (user_id),
    CONSTRAINT fk_daily_reports_holiday_type
        FOREIGN KEY (holiday_type) REFERENCES holiday_types (holiday_type),
    CONSTRAINT fk_daily_reports_break_type
        FOREIGN KEY (break_type_id) REFERENCES break_types (break_type_id),
    CONSTRAINT fk_daily_reports_work_time_type
        FOREIGN KEY (work_time_type_id) REFERENCES work_time_types (work_time_type_id),
    CONSTRAINT ck_daily_reports_status
        CHECK (approval_status IN ('DRAFT', 'PENDING', 'REJECTED', 'APPROVED')),
    CONSTRAINT ck_daily_reports_time_order CHECK (
        (start_time_minutes IS NULL AND end_time_minutes IS NULL)
        OR (
            start_time_minutes IS NOT NULL
            AND end_time_minutes IS NOT NULL
            AND end_time_minutes > start_time_minutes
        )
    ),
    CONSTRAINT ck_daily_reports_start CHECK (
        start_time_minutes IS NULL OR start_time_minutes BETWEEN 0 AND 1439
    ),
    CONSTRAINT ck_daily_reports_end CHECK (
        end_time_minutes IS NULL OR end_time_minutes BETWEEN 0 AND 1439
    ),
    CONSTRAINT ck_daily_reports_nonnegative CHECK (
        (break_minutes IS NULL OR break_minutes >= 0)
        AND (work_minutes IS NULL OR work_minutes >= 0)
        AND (regular_work_minutes IS NULL OR regular_work_minutes >= 0)
        AND (overtime_work_minutes IS NULL OR overtime_work_minutes >= 0)
        AND (night_work_minutes IS NULL OR night_work_minutes >= 0)
    )
);

CREATE INDEX ix_daily_reports_calendar
    ON daily_reports (
        report_date,
        employee_user_id,
        group_id,
        approval_status,
        holiday_type
    );

CREATE TABLE daily_report_work_items (
    work_item_id VARCHAR(40) NOT NULL,
    report_id VARCHAR(40) NOT NULL,
    project_id VARCHAR(20) NOT NULL,
    work_category_id VARCHAR(20) NOT NULL,
    work_minutes INTEGER NOT NULL,
    display_order INTEGER NOT NULL,
    CONSTRAINT pk_daily_report_work_items PRIMARY KEY (work_item_id),
    CONSTRAINT fk_daily_report_items_report
        FOREIGN KEY (report_id) REFERENCES daily_reports (report_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_daily_report_items_project
        FOREIGN KEY (project_id) REFERENCES projects (project_id),
    CONSTRAINT fk_daily_report_items_category
        FOREIGN KEY (work_category_id) REFERENCES work_categories (work_category_id),
    CONSTRAINT ck_daily_report_items_minutes CHECK (work_minutes >= 1)
);

CREATE INDEX ix_daily_report_items_report
    ON daily_report_work_items (report_id);
