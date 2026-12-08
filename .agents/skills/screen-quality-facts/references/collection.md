# 事実収集と表示の実行方法

この手順はAIProject用である。`ai-learning-lab` では[このリポジトリでの実行方法](ai-learning-lab.md)のパスとコマンドを使い、`skills/screen-quality-facts/...` を流用しない。

AIProjectのルートからNode.jsを使う。対象画面と入力資料を先に確定し、出力ディレクトリーを作成する。以下は日報検索の機能単位資料を指定する例で、検索画面にすべてのケースが対応するという意味ではない。

```powershell
New-Item -ItemType Directory -Force 'docs/設計書/品質確認用画面/日報検索' | Out-Null
node skills/screen-quality-facts/scripts/collect-quality-facts.cjs --screen '日報検索' --case-file 'docs/設計書/テスト設計/日報検索/daily-report-search-cases.json' --verification-file 'docs/設計書/テスト設計/日報検索/verification-results.json' --output 'docs/設計書/品質確認用画面/日報検索/facts.json'
node skills/screen-quality-facts/scripts/render-quality-facts.cjs 'docs/設計書/品質確認用画面/日報検索/facts.json' 'docs/設計書/品質確認用画面/日報検索/facts.html'
```

`facts.html`は収集した事実の確認用であり、品質確認画面の入口ではない。入口は[共通フォーマット](report-format.md)の表示用データから別に生成し、事実の収集結果と混ぜない。

`--verification-file`は省略できる。入力・出力は対象プロジェクトのルート内に指定する。収集時の作業ツリー情報は出典作成時の状態ではない。ケースのID、名称、対象、設計・受け入れ条件の参照、テスト・証跡の識別子、ケースに記録された各状態を抽出する。検証結果は対応する構造の機能別JSONから限定した属性のみ取得する。前提、操作、期待値、設計本文、画像、対応外形式のカバレッジやその他の資料は自動収集しない。出典と未収集箇所を確認し、必要な補足は別資料に残す。

ログインのWORK-126検証記録を指定するときは、`--verification-file 'docs/設計書/テスト設計/ログイン/実行結果/WORK-126/verification.json' --verification-format login-work-126`を追加する。この形式では記録日時と、記載されたバックエンド・フロントエンドのカバレッジ値、ブラウザーの実行条件等を限定的に取得する。対象、分母、単位は原資料で確認し、他時点や画面単独の数値に読み替えない。

収集器は構造化された入力本文や認証値を含む可能性のある属性を値ごと除外し、欠落と区別して出典と位置を表示する。検出には漏れがあるため、生成物を共有する前に人が内容を確認する。

同じ出典と条件なら、収集JSONとHTMLは既存の内容を再利用する。収集時刻・作業ツリー情報は最初の収集時点のまま残る。出典や条件が変わった場合は、異なる出力先を用意する。既存ファイルを編集して上書き対象にしない。複数画面では、この2コマンドを画面と入力の確定済み対応に対して繰り返す。対応付けは自動推測しない。

収集・表示の成否は資料処理の結果であり、製品テストの実行や品質の判定ではない。自由記述の共有前確認、未収集事項、出典の状態を確認する。
