# 決定論的なテスト・品質検証ハーネス

このハーネスはJUnit 5/Surefire、QuickTheories、JaCoCo、Vitest、fast-check、Stryker、Playwright、Z3で、固定された入力や時計を使うテストと機械可読レポートを実行します。移行元AIProjectにあった作業計画・証跡CLIやSkill評価CLIは移植対象ではなく、このリポジトリにはありません。作業ログ・指摘の正本は引き続きCSVです。

## 現在の構成

| 領域 | 設定 | 実行結果と境界 |
| --- | --- | --- |
| Java単体/API | JUnit 5、Maven Surefire 3.5.4。JUnit XMLは`backend/target/surefire-reports/`へ出力。 | `./scripts/test-backend.ps1`。日本語Windowsパスでは一時ASCIIドライブを使ってMavenを起動。DB依存テストは専用プロパティなしではスキップ。 |
| Javaプロパティ | QuickTheories 0.26。固定seed `20261122`、200例（1件は100例）。 | `./scripts/test-backend.ps1`に含まれるJUnitテストとして実行。試行数をテストケース数へ加算しない。 |
| Javaカバレッジ | JaCoCo 0.8.13。通常test時にデータを収集し、`test` phaseでHTML/XMLを生成。 | `backend/target/site/jacoco/`。ASCII一時ドライブからのMaven実行でexec/XML/HTML生成を確認。通常JUnit実行ではDBテストをskipするため、生成レポートは機能カバレッジの証拠ではない。テストJVMが起動しない場合、実行データがなくレポートは生成されない。`CLASS`要素の認証クラスを`LINE 0.90`で判定し、認証テストを外すと失敗することを2026-12-09に確認済み。 |
| Java変異 | PIT 1.30.1、JUnit 5 plugin 1.2.3を`mutation` profileに設定。 | 2026-12-03に認証パッケージ14クラス・33テストクラスを対象に実行し、129変異（検出112、生存14、未被覆3、タイムアウト0、エラー0）を`mutations.xml`へ記録。認証外の共通クラスは未測定。空対象を成功扱いしない。 |
| TypeScript単体・プロパティ | Vitest 5.1.1、jsdom 29.1.1、fast-check 4.11.0。seedを固定し、固定時計・単一workerで実行。 | `npm test`。fast-checkはテストごとに200〜1000入力、seed `20261122`。この範囲の試行は証明ではない。 |
| TypeScriptカバレッジ | Vitest V8 coverage 5.1.1。`frontend/src/**/*.ts`（`main.ts`除外）を測定し、行90%を`thresholds.lines`で判定。 | `npm run test:coverage`。行カバレッジは機能全体の正しさを保証しないため、分岐・変異・E2Eの結果と併読する。 |
| TypeScript変異 | Stryker 10.1.1、Vitest runner 10.1.1。並行度4、非incremental、JSON/HTML出力。`break: 80`・`high: 90`を設定。 | `npm run test:mutation`。2026-12-09の生レポートは437変異（検出351、生存79、未被覆7、タイムアウト0）、スコア80.32%。90%目標には未達で、成功スコアを製品品質の基準としない。 |
| ブラウザーE2E | Playwright 1.65.1、Chromium。`webServer`でビルドして`vite preview`を起動。テストごとに時計を固定。 | `npm run e2e`。本番ビルド`frontend/dist/`を配信して検証する。Chromiumは`npx playwright install chromium`で取得する。 |
| 形式検証 | Z3 5.0.0（`z3-solver==5.0.0.0`）、Python 3.12.10（ローカル）/ 3.12.16（CI）、PyYAML 6.0.3（CI定義検査）。宣言モデルと実装モデルは`formal/login/`で分離。 | `pwsh -File ./scripts/verify-formal.ps1`。2026-12-04に57/57件が期待結果（`unsat` 12、`sat` 45、`unknown` 0）。証跡は`docs/設計書/テスト設計/ログイン/形式モデル検査/formal-verification.json`。入力検査・期限・延長だけが対象で、DB・BCrypt・HTTP・画面・同時実行・UTF-8バイト長はモデル外。 |
| Skillのスクリプト | Node.js 24の`node:test`。`.agents/skills/**/scripts/*.test.cjs`を列挙して実行し、列挙漏れは失敗として扱う。 | `node scripts/test-skill-scripts.mjs`。2026-01-05時点で8ファイル52件（ケース生成・品質確認表示・集計・状態語彙検査）が全て成功。あわせて`check-skill-data.cjs`が同梱テンプレートの必須項目と状態語彙を検査する。 |
| CI | `.github/workflows/quality-harness.yml`。JUnit/JaCoCo、一時PostgreSQL上のDBテスト、Vitest/coverage/build、Playwright、Stryker、Z3形式検証、Skillのスクリプト検査を別jobで実行。 | 2026-12-09の`learning_15117`で全9ジョブ成功（run 48170902678）。mainは未マージ。Java PITは認証パッケージで実行済みだが、CIへのバックエンドPIT job追加と認証外の測定は未対応。形式検証jobは追加済み。 |

Node/npm依存のバージョンは`package.json`と`package-lock.json`に固定。`minimatch`と`qs`のoverrideはlockfileへ固定していますが、2026-12-09時点の`npm audit`は開発時依存に2件（critical 1、low 1。cross-spawn、minimatch）を報告しており、監査0件ではありません。本番依存（`--omit=dev`）は0件です。Java依存/Pluginは`backend/pom.xml`で管理します。Playwrightのブラウザー本体はnpm lockfile外なので、CIでChromiumをインストールします。

## 実行コマンド

リポジトリルートから実行します。

```powershell
npm ci
npm run typecheck
npm test
npm run test:coverage
npm run build
npx playwright install chromium
npm run e2e
npm run test:mutation

./scripts/test-backend.ps1
./scripts/test-db-access.ps1

pwsh -File ./scripts/setup-formal-verification.ps1
pwsh -File ./scripts/verify-formal.ps1

node scripts/test-skill-scripts.mjs
node .agents/skills/screen-quality-facts/scripts/check-skill-data.cjs --kind=case .agents/skills/pre-implementation/assets/test-cases-template.json
node .agents/skills/screen-quality-facts/scripts/check-skill-data.cjs --kind=report .agents/skills/screen-quality-facts/assets/screen-quality-report-data.template.json
```

JUnit単体テストは決まったクラス順で逐次実行します。テストへシステム時刻、未固定乱数、並列完了順、ネットワーク等の環境依存を持ち込まず、時計・seed・非同期応答を制御してください。JavaのプロパティテストはQuickTheoriesの固定seed、TypeScriptはfast-checkの固定seedを使います。プロパティテストの失敗時はseed・生成入力・縮小pathを保存して、反例を具体例の回帰ケースへ加えます。

`./scripts/test-backend.ps1`はMavenを`backend/`のASCII一時ドライブから実行します。`./scripts/test-db-access.ps1`はPostgreSQLの一時クラスタをループバックで起動し、専用テストロールからDBアクセス・利用者リポジトリ・認証HTTP統合の各テストを実行し、後始末します。両方のスクリプトはWindowsで日本語等の非ASCII文字を含むパスに対し、一時ASCIIドライブ割当を利用します。`npm run build`も同じくViteのパス由来異常終了を避けるため一時ドライブ割当を使用します。既存DBサービス・設定には触れません。詳細は[開発構成](開発構成.md#dataaccessのdbテスト)を参照してください。

## レポートの読み方

- JUnit XMLのtests/failures/errors/skippedを見て、スキップを成功件数に混ぜない。
- JaCoCoは認証クラス、Vitestは`frontend/src/**/*.ts`を対象にした数値ゲートであり、業務全体の正しさを保証しない。未通過行と除外クラスを確認する。
- Strykerのsurvived/no coverage/timeout/errorを個別に確認する。色、終了コード0、単一スコアだけで合格としない。
- PITの「No mutations found」は実行・検証の完了ではない。Java製品コードに有意な対象ができた後に、関連テストとともに測定する。
- 形式検証はZ3 5.0.0で57件を実行済み。`unsat`は反例なし、`sat`はwitnessまたは負のコントロール、`unknown`は未判定として合格にしない。移行元AIProjectの旧Z3モデルや旧16件の結果は現在の証跡として転記しない。
- 最小サンプルの成功はハーネスの動作確認であり、未実装機能、仕様カバレッジ、システム全体の正しさの主張ではない。
