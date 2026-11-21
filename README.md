# 日報管理システム

AIを活用した開発の学習を目的とした、ログインと日報登録・参照のサンプルアプリケーションです。

## 構成

- フロントエンド: HTML、TypeScript、Vite、Vitest
- バックエンド: Java 21、Spring Boot、Maven、Spring Security、JDBC
- データベース: PostgreSQL
- テスト用データベース: H2

画面・業務仕様は[基本設計の目次](docs/設計書/基本設計/README.md)を参照してください。

## 実装済み機能

- ログイン、ログアウト、セッション期限、CSRF
- 社員・上長・管理者の権限別日報検索
- 日報カレンダーと一覧
- 日報登録、編集、詳細
- 管理者向けの利用者一覧・利用者登録
- 休日区分別の入力制御
- 休憩・通常勤務・残業・深夜の分単位自動計算
- 作業明細と日報ヘッダのトランザクション保存

## 起動

### PostgreSQL

ローカル用のPostgreSQL 17と`daily_report` DBを作成済みの場合、
接続値はGit対象外の`.env.local`へ設定します。ひな形は
[`.env.local.example`](.env.local.example)を参照してください。

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5432/daily_report
SPRING_DATASOURCE_USERNAME=daily_report_app
SPRING_DATASOURCE_PASSWORD=<local-database-password>
```

`local`プロファイルは、リポジトリ直下または現在位置の`.env.local`を
プロパティファイルとして読み込みます。URLとユーザー名の既定値は作成済みDBと
一致し、パスワードだけは`.env.local`から読み込みます。

作成済みのPostgreSQLへ接続してバックエンドを起動します。

```shell
mvn -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=local
```

`local`プロファイルは、127.0.0.1へバインドし、ローカルHTTPで開発できる
ようにセッションCookieの`Secure`属性だけを無効にします。ローカルで使う
デモ利用者の作成は`APP_DEMO_PASSWORD`が設定された場合に限られます。

初期管理者を作る場合は、Git対象外の`.env.local`へ
`APP_BOOTSTRAP_ADMIN_EMPLOYEE_ID`、`APP_BOOTSTRAP_ADMIN_LOGIN_ID`、
`APP_BOOTSTRAP_ADMIN_NAME`、`APP_BOOTSTRAP_ADMIN_PASSWORD`をまとめて設定して
1回だけ起動します。既存の同一ログインIDが管理者なら再実行時は更新せず
スキップし、パスワードはBCryptハッシュだけをDBへ保存します。登録後は
4変数を`.env.local`から削除してください。

### フロントエンド

別のターミナルで次を実行します。

```shell
npm ci
npm run dev
```

フロントエンドは `http://127.0.0.1:5173` で起動し、`/api`を
`http://127.0.0.1:8080`へプロキシします。

## H2を使ったローカル確認

次の方法ではテスト実行用クラスパスを使い、PostgreSQLなしで画面とAPIを確認できます。

```shell
mvn -f backend/pom.xml spring-boot:test-run -Dspring-boot.run.profiles=test
```

`APP_DEMO_PASSWORD`を事前に設定すると、次のデモログインIDを使えます。

- `demo.employee`: 社員
- `demo.manager`: 上長
- `demo.admin`: 管理者

パスワードは環境変数で指定した値を共通で使用します。値はソースやログへ記録しません。

## 検証

```shell
npm test
npm run build
mvn -f backend/pom.xml verify
```

GitHub Actionsの[CI](.github/workflows/ci.yml)でも同じ検証を実行します。

## カバレッジ

フロントエンドとバックエンドをまとめて検証し、HTMLレポートを生成します。

```shell
npm run coverage
```

生成後は [`coverage/index.html`](coverage/index.html) を開きます。
詳細レポートは `coverage/frontend/index.html` と
`coverage/backend/index.html` に生成されます。個別に実行する場合は
`npm run coverage:frontend` と `npm run coverage:backend` を使用します。
`npm run coverage`では、フロントエンドの行カバレッジ50%未満または
バックエンドの行カバレッジ90%未満をビルド失敗として扱います。

GitHub ActionsではHTMLレポートをフロントエンド・バックエンドごとの
ダウンロード可能なアーティファクトとして保存します。

作成済みPostgreSQLに対する接続・スキーマ・Spring JDBCの実DBテストも
次の環境変数を付けて実行できます。

```powershell
$env:RUN_POSTGRES_INTEGRATION_TESTS='true'
mvn -f backend/pom.xml verify
Remove-Item Env:RUN_POSTGRES_INTEGRATION_TESTS
```

PostgreSQL実DBテストはDBへ書き込まず、接続メタデータ、初期マスタ、認証時の
DB検索だけを確認します。

実施項目、期待結果、環境、実行結果は
[テスト仕様書](docs/テスト仕様書/テスト仕様書.md)に記録します。
閲覧・印刷用の実行結果サマリーは
[テスト結果報告書（HTML）](docs/テスト結果/テスト結果.html)を参照してください。
