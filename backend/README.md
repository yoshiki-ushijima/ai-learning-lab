# Backend (Spring Boot)

このディレクトリは日報管理システムのバックエンド実装です。

## 技術構成

- Java 21
- Spring Boot 3.4
- Spring MVC / Spring Security / Spring Data JPA
- PostgreSQL
- Maven

## 起動前準備

1. PostgreSQL を起動し、任意のDB（例: `ai_learning_lab`）を作成します。
2. ローカルHTTP用設定 [application-local.yml](./src/main/resources/application-local.yml) を利用します。APIは `127.0.0.1` に限定し、Cookieの `Secure` のみ無効化します。
3. 環境変数で接続先を上書きできます。
   - `APP_DB_URL`
   - `APP_DB_USERNAME`
   - `APP_DB_PASSWORD`

## 起動

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

`schema.sql` と seed SQL は起動時に自動適用されます。

## サンプルログイン

- 社員: `employee001` / `password`
- 上長: `manager001` / `password`
- 管理者: `admin001` / `password`

## API契約（実装）

- `GET /api/auth/csrf`
- `GET /api/auth/me`
- `POST /api/auth/login` (`{ "loginId": "...", "password": "..." }`)
- `POST /api/auth/logout`
- `GET /api/master-data`
- `GET /api/daily-reports`
- `GET /api/daily-reports/options`
- `GET /api/daily-reports/{id}`
- `PUT /api/daily-reports/{id}`
- `GET /api/daily-reports/date/{date}`
- `POST /api/daily-reports`

## 主要仕様

- Cookieセッション認証 + CSRF保護
- 未認証 401、権限外 403、未存在 404、重複/編集不可 409
- 入力エラー 400 は構造化JSONで返却
- ログイン/日報保存の厳格JSON（未知項目拒否、型暗黙変換拒否）
- 社員/上長/管理者の閲覧・更新権限をロールと履歴スナップショット（group_id）で判定
- 日報ヘッダと明細を同一トランザクションで保存
- 休憩時間・実勤務時間・通常/残業/深夜時間を分単位で算出
- 検索並び順は `report_date DESC, employee_id ASC, report_id ASC`
