-- 概要: 開発・試験用のログイン確認データ。
-- How: 毎回投入しても既存行を壊さないよう user_id の衝突を無視する。パスワードは開発用の固定ハッシュのみを置く。
-- 注意: このファイルは開発・試験専用。本番の初期管理者は initial_admin.sql を使う。
INSERT INTO users (user_id, employee_id, login_id, password_hash, user_name, user_role, group_id, group_name, break_type_id, break_type_name, work_time_type_id, work_time_type_name)
VALUES
    ('U0001', 'E0001', 'employee001', '$2a$10$/B.AueytB4j6DMQ0psL2nuh0pZxUbtH/MvZcWNn4sBnBBCXQ/n3mK', '山田 太郎', 'EMPLOYEE', 'G001', '開発一課', 'B001', '昼休憩', 'W001', '標準勤務'),
    ('U0002', 'E0002', 'manager001', '$2a$10$/B.AueytB4j6DMQ0psL2nuh0pZxUbtH/MvZcWNn4sBnBBCXQ/n3mK', '佐藤 花子', 'MANAGER', 'G001', '開発一課', NULL, NULL, NULL, NULL),
    ('U0003', 'E0003', 'admin001', '$2a$10$/B.AueytB4j6DMQ0psL2nuh0pZxUbtH/MvZcWNn4sBnBBCXQ/n3mK', '管理者 一郎', 'ADMIN', NULL, NULL, NULL, NULL, NULL, NULL),
    ('U0004', 'E0004', ' employee001', '$2a$10$/B.AueytB4j6DMQ0psL2nuh0pZxUbtH/MvZcWNn4sBnBBCXQ/n3mK', '先頭空白 検証', 'EMPLOYEE', 'G002', '開発二課', 'B001', '昼休憩', 'W001', '標準勤務'),
    ('U0005', 'E0005', 'employee002', '$2a$10$Of5Vy8M6kjJwvxMbPhIIZeGqQj5S0VC7oh1SehkEe.GjnkzJDOQ0u', '空白 次郎', 'EMPLOYEE', 'G002', '開発二課', 'B001', '昼休憩', 'W001', '標準勤務')
ON CONFLICT (user_id) DO NOTHING;
