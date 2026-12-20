# 日報管理フロントエンド

## 開発

```powershell
npm install
npm run dev
```

Viteは `127.0.0.1:5173` で起動し、`/api` を `127.0.0.1:8080` へプロキシします。

## 検証

```powershell
npm run test:run
npm run build
```

画面はログイン、日報カレンダー・一覧、登録、編集、詳細の構成です。APIエラー、セッション期限切れ、二重送信、遅延応答、検索条件の復元を共通処理します。
