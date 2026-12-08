-- 概要: 本番環境の初期管理者を1回だけ作成する構築手順用SQL。
-- How: psql変数でログインIDとBCryptハッシュを渡す。平文パスワードは資料・リポジトリへ記載しない。
-- 実行例: psql "$DATABASE_URL" -v admin_user_id=U0001 -v admin_employee_id=E0001 -v admin_login_id=admin001 -v admin_user_name=管理者 -v admin_password_hash='$2a$10$...' -f db/data/initial_admin.sql
INSERT INTO users (user_id, employee_id, login_id, password_hash, user_name, user_role)
VALUES (:'admin_user_id', :'admin_employee_id', :'admin_login_id', :'admin_password_hash', :'admin_user_name', 'ADMIN')
ON CONFLICT (user_id) DO NOTHING;
