# AI開発ハーネス

AI支援による実装・レビュー・調査を、同じ入力契約と検証手順で実行するための基本ハーネスです。
実装の正本は既存の設計書に置き、ハーネスは参照・検査・結果記録を担当します。

## 構成

- `harness.json`: 必須資料、警告対象の参照先、実行する検証
- `run.ps1`: 全処理のエントリーポイント
- `checks/`: 事前検査とコマンドベースの検証
- `schemas/`: タスク入力と実行結果のJSON Schema
- `workflows/`: 実装、レビュー、調査の共通手順
- `scenarios/smoke/`: ハーネス自身のスモークシナリオ
- `reports/`: ローカル実行結果。JSONレポートはGit管理対象外

設定をJSONにしているため、YAMLパーサーなどの追加依存は必要ありません。

## 前提

- Windows PowerShell 5.1またはPowerShell 7
- Node.jsの`npx`。Markdownlintを実行するために必要
- `pom.xml`作成後はMaven
- `package.json`に`test`スクリプトを追加後はnpm
- `gitleaks`はインストール済みの場合だけ実行

アプリケーション本体が未作成の段階では、MavenとVitestは対象ファイルがないため
`skip`になります。対象ファイルが追加された後は自動的に実行されます。

## 実行

事前検査だけを実行します。

```powershell
.\harness\run.cmd -Mode preflight
```

Markdownlintと利用可能なプロジェクト検査を実行します。

```powershell
.\harness\run.cmd -Mode verify
```

スモークシナリオを含む全検査を実行します。

```powershell
.\harness\run.cmd `
  -Mode all `
  -TaskPath .\harness\scenarios\smoke\task.json `
  -ExpectedPath .\harness\scenarios\smoke\expected.json
```

`run.cmd`はWindowsの既定実行ポリシーに影響されない範囲で、単発のPowerShell実行に
実行ポリシー`Bypass`を指定します。PowerShell 7やLinuxでは`run.ps1`を直接使用できます。

既定の結果は`harness/reports/latest.json`に保存されます。別の保存先を使う場合は
`-ReportPath`を指定します。

## 判定

| 状態 | 意味 | 終了コード |
| --- | --- | --- |
| `pass` | 全必須検査に成功 | 0 |
| `warn` | 継続可能だが設計参照などに要確認事項あり | 0 |
| `skip` | 対象プロジェクトや任意ツールが未導入 | 0 |
| `fail` | 必須入力、契約、コマンドに失敗 | 1 |

警告やスキップを失敗へ変換しません。ただし、結果では明示し、失敗時と同じように
レポートへ出力します。

## AIタスクの入力

タスクは`schemas/task.schema.json`に従うJSONで渡します。目的、対象範囲、
受け入れ条件、制約、参照資料を明示してください。結果は
`schemas/result.schema.json`の形式で出力されます。

## 拡張

- 新しい必須資料は`requiredPaths`へ追加
- 任意の設計参照は`referencePaths`へ追加
- CSV契約は`csvFiles`へ追加
- Maven、npm、静的解析などのコマンドは`commands`へ追加
- 回帰確認が必要なケースは`scenarios/`へ追加

失敗する検査を無効化して通すのではなく、原因または未導入理由を記録してください。
後で対応する問題は`docs/指摘一覧/指摘一覧.csv`へ登録します。
