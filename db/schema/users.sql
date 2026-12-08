-- 概要: ログイン認証が参照する利用者テーブルのスキーマ。
-- How: 事前に1回適用し、アプリ起動時のDDL実行やFlywayには依存しない（NF-DB-006）。
CREATE TABLE IF NOT EXISTS users (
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
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uq_users_employee_id UNIQUE (employee_id),
    CONSTRAINT uq_users_login_id UNIQUE (login_id),
    CONSTRAINT ck_users_role CHECK (user_role IN ('EMPLOYEE', 'MANAGER', 'ADMIN'))
);
