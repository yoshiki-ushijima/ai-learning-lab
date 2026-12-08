# 実行・レビュー欄の件数とSTEP

この手順はAIProject専用である。`ai-learning-lab` には `scripts/test-scopes.json` がなく、既定のclocとWSL前提も一致しないため実行しない。同リポジトリでは表示用データの `metrics` を `null` とし、生成画面で「未確認」と表示する。件数・STEPを推測で記入せず、保存済み記録から対象・分母・時点を特定できる場合だけ別資料に出典付きで記録する。

AIProjectでは、既存の機能別対応表・ケース正本・指摘一覧・保存済み試験記録から機械集計する。人が品質の良否や合否を判定したことにはしない。

1. [集計指定のひな形](../assets/project-metrics-spec.template.json)を新規ファイルとしてコピーする。`feature`は `scripts/test-scopes.json` の機能名、`cases`は対象機能のケースJSON、`issues`は指摘一覧JSONを、プロジェクトルートからのパスで指定する。
2. `tests.frontend` と `tests.backend` には、それぞれ保存済み記録の `path`、実行件数のJSON `pointer`、記録日時の `timePointer`、実行範囲を説明する `scope` を指定する。対象の件数を特定できなければ `null` とし、「未確認」と表示する。ケース設計書の件数やテストファイル数を、実行されたテストケース数へ読み替えない。
3. プロジェクトルートから次のように実行する。既存のclocが別の場所にある場合は `-Cloc` でプロジェクト内のパスを指定する。

   ```powershell
   ./skills/screen-quality-facts/scripts/collect-project-metrics.ps1 -Spec 'docs/設計書/品質確認用画面/<機能名>/metrics-spec.json' -Output 'docs/設計書/品質確認用画面/<機能名>/metrics.json'
   ```

指摘は、対象ケースIDと指摘のケースIDが直接一致するものを重複なく抽出する。そのうち状態欄に「修正済み」「修正・」「是正・」「是正済み」「反映済み」のいずれかを含み、「未修正」「修正不要」「修正保留」「未対応」「未反映」を含まない記録を数える。これは文字列条件に一致した記録件数であり、関連ケースを持たない指摘や、品質の合否を表さない。該当ID・元の状態・出典はJSONに残す。

STEPは機能別対応表の `sources` に一致したフロントエンドとバックエンドの製品ソースを、clocの `code` 列で数える。コメントのみの行と空行を除いた物理行で、コードとコメントの混在行は1行に含む。共通部品など選択範囲外は含まない。対象ファイル、各ハッシュ、計測時刻をJSONへ保存する。

同じ入力と測定値なら出力を再利用し、異なる既存結果は上書きしない。入口HTMLの `metrics` へ出力JSONを指定して[共通フォーマット](report-format.md)から生成する。既存の手編集HTMLへ反映する場合は、元ファイルのSHA-256を確認したうえで `node skills/screen-quality-facts/scripts/update-existing-report-metrics.cjs <metrics.json> <index.html> <SHA-256>` を使う。件数・範囲・時点を出典と照合し、別時点の結果を現在の実行結果に読み替えない。
