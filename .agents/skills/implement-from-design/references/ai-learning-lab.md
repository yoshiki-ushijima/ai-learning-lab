# AI Learning Lab（`ai-learning-lab`）の適用規則

このファイルは、`ai-learning-lab`を対象にこのSkillを使う場合の接続規則です。リポジトリルートの`AGENTS.md`を最優先し、AIProject固有の`project-rules.md`、WORK番号、評価CLI、WSL前提をこのリポジトリへ適用しません。`AIProject/`と`docs/設計書/詳細設計/ログイン_v1`・`ログイン_v2`、`docs/設計書/テスト設計/ログイン_v1`は、明示的な指示がない限り編集・参照の対象外です。

## 参照する正本

| 内容 | プロジェクト相対パス |
| --- | --- |
| 入力境界・作業記録 | `AGENTS.md`、`docs/開発/資料・作業記録の運用.md` |
| 設計の入口 | `docs/設計書/基本設計/README.md` |
| 機能の契約 | `docs/設計書/基本設計/<機能>/基本設計.html`、`docs/設計書/詳細設計/<機能>/index.html` |
| 共通設計 | `docs/設計書/詳細設計/API一覧.md`、`認証・セッション方式.md`、`例外処理・ログ方式.md`、`DBアクセス方式.md`、`受け入れ条件.md`（後四つも同じ詳細設計ディレクトリ） |
| 確認ケース | `docs/設計書/テスト設計/<機能>/cases.json`、`cases.csv`、`index.html` |
| 作業記録 | `docs/作業ログ/作業ログ.csv` |
| 指摘管理 | `docs/指摘一覧/指摘一覧.csv` |
| 実行方法 | `docs/開発/AI作業ハーネス.md`、`docs/開発/テスト実行.md`、`docs/開発/開発構成.md` |
| コーディング基準 | `docs/開発/ファイル命名規則.md`、`docs/開発/ソースコメント規則.md` |

`docs/設計書/README.md`、`docs/設計書/詳細設計/静的解析ルール.md`、`docs/設計書/テスト設計/指摘一覧.html`、AIProjectの`test -Feature`・`run`・`assess`・`check`・Skill評価CLIは、このリポジトリには存在しない。存在しないコマンドや資料を前提にせず、上表の実在する入口を使う。

## 実行と完了条件

- 変更前に`docs/作業ログ/作業ログ.csv`の既存行を引き継ぎ、対象・対象外・未決・選択済みモード・完了条件を記録する。読み取りだけの相談に実装工程を追加しない。
- Javaは`./scripts/test-backend.ps1`、TypeScriptは`npm test`、E2Eは`npm run e2e`、変異テストは`npm run test:mutation`またはPITを使う。コマンドの詳細とレポート先は`docs/開発/テスト実行.md`を正本とする。
- JavaのプロパティベーステストはQuickTheories 0.26、固定seed `20261122`を使う。TypeScriptはfast-check、固定seed `20261122`を使う。試行数をテストケース数へ加算しない。
- フロントエンドのカバレッジは`npm run test:coverage`の`thresholds.lines: 90`で判定する。バックエンドは現時点でJaCoCoの数値ゲートが未設定であり、レポート生成をゲート通過と読み替えない。実装時に`backend/pom.xml`へ対象と`LINE 0.90`を設定する。
- UI確認はPlaywrightの`page.setViewportSize`と`page.screenshot`で幅・高さを変えて撮影する。DeepAI Codeの`preview_resize`は現行環境にないため、プレビューでは`preview_status`の実測CSS幅を記録し、幅変更が必要ならPlaywrightで別途撮影する。撮影・目視できない場合はUI確認を未完了とする。
- 全体回帰・全体E2E・全体変異は夜間・CIへ分ける。部分実行の成功を全体の成功へ読み替えない。サブエージェントレビューが利用できない場合は、理由と未確認範囲を記録して工程を未完了とする。
- 設計・ケースの承認状態と実行状態を混同しない。実装したことを根拠に承認待ちを承認済みへ変えない。新規の指摘は`docs/指摘一覧/指摘一覧.csv`へ登録する。
