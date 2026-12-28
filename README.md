# 日報管理システム

`docs/設計書/基本設計` を基に実装した、社内向けの日報管理システムです。

## 構成

- バックエンド: Java 21、Spring Boot、Maven、Spring Security、Spring Data JPA
- フロントエンド: HTML、TypeScript、Vite、Vitest
- データベース: PostgreSQL

## 開発環境

必要なツールは次のとおりです。

- Java 21
- Maven 3.9以降
- Node.js 20以降とnpm
- Docker（PostgreSQLをコンテナーで起動する場合）

## 起動手順

### 1. PostgreSQL

```powershell
docker compose up -d postgres
```

既存のローカルPostgreSQLを使う場合は、`backend/README.md` の環境変数を参照してください。

### 2. バックエンド

```powershell
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

バックエンドは `http://localhost:8080` で起動します。

### 3. フロントエンド

```powershell
cd frontend
npm install
npm run dev
```

フロントエンドは `http://localhost:5173` で起動します。APIリクエストはViteの開発プロキシを介してバックエンドへ転送されます。

## サンプルユーザー

初期データを適用すると、次のログインIDで確認できます。サンプルパスワードはすべて `password` です。

| ロール | ログインID |
| --- | --- |
| 社員 | `employee001` |
| 上長 | `manager001` |
| 管理者 | `admin001` |

## テスト

```powershell
cd backend
mvn test

cd ..\frontend
npm run test
npm run build
```

## 関連資料

- [構築スキル](docs/スキル/README.md)
- [単体テストカバレッジ](docs/単体テスト/README.md)
- [基本設計](docs/設計書/基本設計/README.md)
- [DB設計](docs/設計書/基本設計/DB設計/README.md)
- [バックエンド](backend/README.md)
- [フロントエンド](frontend/README.md)

サンプル構成のDB接続情報は開発用途のみです。本番環境では、外部の秘密管理から安全に設定してください。
