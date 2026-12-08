# ai-learning-labでの画面品質確認資料

このリポジトリで `screen-quality-facts` を使うときは、AIProject向けの `references/collection.md` や `references/metrics.md` のパスをそのまま使わない。対象は `AGENTS.md`、`docs/開発/README.md`、`docs/設計書/基本設計/README.md` で確認する。これらはプロジェクトルートからのパスとして扱う。

## このリポジトリの配置

- Skill: `.agents/skills/screen-quality-facts/`
- 画面一覧・基本設計: `docs/設計書/基本設計/<画面名>/`
- 詳細設計: `docs/設計書/詳細設計/<機能名>/index.html`
- 確認ケース: `docs/設計書/テスト設計/<機能名>/cases.json` と `index.html`
- 作業ログ: `docs/作業ログ/作業ログ.csv`、指摘: `docs/指摘一覧/指摘一覧.csv`
- 画面証跡: `docs/作業ログ/証跡/<機能名>/`
- フロントカバレッジ: `frontend/coverage/coverage-summary.json`
- バックエンドカバレッジ: `backend/target/site/jacoco/jacoco.csv`
- フロント変異テスト: `frontend/reports/mutation/mutation.json`

出力先の指定がなければ、`docs/設計書/品質確認用画面/<機能名>/` に置く。既存の資料がある場合は、その収集日・出典・生成手順を確認し、別の日時の値で上書きしない。

## 事実収集

リポジトリのルートで、対象画面と入力資料を確定してから実行する。`<機能名>` は実際のディレクトリ名に置き換える。

```powershell
New-Item -ItemType Directory -Force 'docs/設計書/品質確認用画面/<機能名>' | Out-Null
node .agents/skills/screen-quality-facts/scripts/collect-quality-facts.cjs --screen '<画面名>' --case-file 'docs/設計書/テスト設計/<機能名>/cases.json' --output 'docs/設計書/品質確認用画面/<機能名>/facts.json' --project-root '.'
node .agents/skills/screen-quality-facts/scripts/render-quality-facts.cjs 'docs/設計書/品質確認用画面/<機能名>/facts.json' 'docs/設計書/品質確認用画面/<機能名>/facts.html'
```

この手順で作る `facts.html` は、機械収集した事実の確認用であり、品質確認画面の入口ではない。入口は[共通フォーマット](report-format.md)に従い、`assets/screen-quality-report-data.template.json` から `report-data.json` を作成して `render-screen-quality-report.cjs` で `index.html` を生成する。`facts.json` と `report-data.json` は用途が異なるため混ぜない。

ケースJSONの `scope` は機能単位であり、画面との対応を自動推定しない。`cases.json` がない場合は、ケースを推測で作らず未収集とする。

## 実行・レビュー欄の数値

AIProject用の `collect-project-metrics.ps1` は、`scripts/test-scopes.json`、WSL、既定のclocを前提にしており、このリポジトリでは実行しない。代わりに次を守る。

- 表示用データの `metrics` は `null` とし、生成画面では「未確認」として扱う。
- テスト件数、指摘対応件数、STEPを推測で記入しない。保存済みの実行記録から対象・分母・時点を特定できる場合だけ、出典付きで別資料に記録する。
- フロントとバックの実行件数を合算しない。ケース設計書の件数を実行件数に読み替えない。

## 変異テスト

`frontend/reports/mutation/mutation.json` はStrykerの生レポートである。`testResults.mutation.frontend` には次の形式を指定する。

```json
{
  "path": "frontend/reports/mutation/mutation.json",
  "format": "stryker-raw",
  "scope": "フロントエンド認証機能",
  "note": "Stryker生レポート。実行日時と作業IDはレポートに含まれない。"
}
```

総数とKilled・Survived・NoCoverage・Timeout・CompileError・RuntimeErrorは `files[].mutants[].status` から機械集計する。`recordedAt` と `work` がない場合は「未記録」と表示され、スコアや合否は算出しない。

## プロパティベーステスト

`property-verification` 形式の保存済みJSONがある場合だけ指定する。観点、ツール、結果、テスト数、生成試行数、seed、別seed結果が出典に揃っていない場合は、`property` を `null` または理由付きの未収集とする。反例本文や秘密情報を転記しない。

## Skillの正本と同期

このリポジトリの `.agents/skills/screen-quality-facts/` を正本とする。グローバル環境 `$HOME\.agents\skills\screen-quality-facts` は実行時に読み込まれるコピーなので、変更後はリポジトリのルートで次を実行して差分を確認し、必要なら同期する。

```powershell
./scripts/sync-screen-quality-skill.ps1 -Check
./scripts/sync-screen-quality-skill.ps1 -Apply
```

`-Check` が差分ありで終了した状態を放置しない。`-Apply` はリポジトリ側のファイルをグローバル側へコピーするだけで、リポジトリにない余分なファイルは削除しない。

## Skill本体の変更確認

スクリプトや資料のひな形を変更した場合は、リポジトリのルートで次を実行する。

```powershell
node --test ".agents/skills/screen-quality-facts/scripts/*.test.cjs"
python -m unittest discover -s ".agents/skills/screen-quality-facts/scripts" -p "test_*.py"
```
