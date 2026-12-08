# WSL実行環境

この手順は元プロジェクトのWindows/WSL環境向けです。コマンド例は対象リポジトリに対応する`./scripts/wsl.ps1`等が実在するときだけ使用してください。このリポジトリに同じ起動スクリプトがあるとは限りません。

Windowsの編集元をLinuxの専用作業領域へ同期して検証する場合、ツール・依存キャッシュは保持し、旧ソース・生成物・DBを再実装へ流用しない方針を示します。

```powershell
./scripts/wsl.ps1 setup
./scripts/wsl.ps1 info
./scripts/wsl.ps1 test
./scripts/wsl.ps1 check
./scripts/wsl.ps1 build
./scripts/wsl.ps1 check-docs
./scripts/wsl.ps1 formal
```

既存セットアップ済みならsetupの再実行は不要です。対象プロジェクトにREADMEがある場合は、起動・DB・試験の現行手順をそちらと[テスト実行](テスト実行.md)、[再現性測定](再現性測定.md)で確認してください。

形式検証を初めて使う既存環境ではpython3-venvを追加する。`formal`は固定Z3を専用venvへ導入し、出典資料も対象を限定して同期する。判定・対応確認と回収先は[形式検証](形式検証.md)を参照する。

WindowsのNode.jsからPlaywrightを使う場合は、プロジェクトのルートで `pnpm exec playwright install chromium` を実行し、Windows用ブラウザーを導入する。WindowsとWSLのブラウザーは別々に管理される。機能別E2Eは引き続きWSLの実行手順に従う。

ソース同期時は削除も専用コピーへ反映する。依存・ツール・DB・生成物は通常同期から除外する。整形は事前ハッシュと編集元を比較して競合を検出し、整形対象の変更だけを回収する。Markdown専用のformat-docs/check-docsも使用できる。

再実装開始時の空DBはdaily_report_rebuildとdaily_report_rebuild_test。DB初期化は接続先とロール・DBの作成までを担当し、業務DDLを適用しない。旧DBは評価用の退避記録を確認するまでは再利用しない。
