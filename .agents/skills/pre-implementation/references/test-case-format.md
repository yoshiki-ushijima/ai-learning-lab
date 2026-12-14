# 確認ケースの表示仕様

表示する項目と文字表現を定める。生成・点検の順序は[生成手順](case-generation-procedure.md)を参照する。ユーザーが指定した形式を優先し、指定がなければ本形式を使う。既存資料がある場合はID・根拠・期待結果・状態を維持して表示を合わせる。

## 閲覧用の4項目

ケース名は開閉見出しへ置き、詳細は次の日本語4項目に固定する。JSONの属性名を画面のラベルとして列挙しない。

| 表示項目         | 内容と更新元                                                                                                                    |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| ID／根拠         | `id`、`acceptanceIds`、`designSources`、必要な`relatedIssueIds`と`basisClassification`。参照元・推論・確認待ちを区別する。      |
| 機能／分類       | `scope`、`category`。分類見出しでは読み手が探せる名称を使う。                                                                   |
| 確認内容・前提   | `expectedResult`と`precondition`。API・表示・DB・副作用に固有の期待がある場合はこの欄で補足する。確認する結果を省略しない。     |
| 具体的入力・操作 | `input`、`steps`、`datasets`。具体的な値・順序・組み合わせを読める形で記載する。APIのJSONキーや識別子は入力値として原文を保つ。 |

- 一覧は機能・分類ごとに分け、ケースIDと名称を開閉見出しにする。必要なケースだけ開けるようにする。
- 共通前提・試験データ・共通の期待は冒頭へ一度だけ記載する。JSONの`commonPreconditions`・`fixtures`・`commonExpectations`で定義し、各ケースには差分の前提を残す。既存データの重複を整理するときは、文字列の類似だけで削除せず、共通項とケース固有条件を照合する。
- 合意・実行・合否、実テストID、証跡、優先度等は管理用JSONへ保持する。同じ状態が全件で共通なら冒頭に一度だけ表示する。状態が異なる場合はケース見出しに日本語で示し、未実行・保留・対象外を隠さない。
- 観点対応、網羅性レビュー、未決事項の詳細は管理用JSON・作業ログ等へ保持し、ケース本文より前へ大きな管理表を積み重ねない。確認待ちの期待結果・対象外理由など判断に必要な情報は該当ケースに表示する。
- CSVも同じ日本語4列とする。閲覧用表示を減らしても根拠・入力・期待結果を削除したり、IDを再採番したりしない。
- HTMLは共通状態を冒頭へまとめる。CSVは単独でも状態を判断できるよう、各行のID/根拠欄へ状態を併記する。保留・対象外等の再確認条件は確認内容・前提欄へ含める。管理用JSONの状態を変更しない。

## 試験入力と特殊文字の表示

- 管理JSONの実際の入力値・期待値は保持し、HTML/CSVで読むための表現だけを変える。
- 書式に使うTAB/改行を除くC0制御文字、DEL、C1制御文字は、生の文字を埋め込まず`\u0000`・`\u007f`・`\u0085`等の可視表記にする。JSONのオブジェクト内で既にエスケープされている表記を重ねて変換しない。
- HTMLの記号はHTMLとして実行されないようエスケープする。CSVは日本語4列と引用符の規則を維持する。表示用の変換を製品の入力正規化と混同しない。

## 生成前の検査

資料を生成する前に、状態語彙と必須項目を機械で確認する。次の2コマンドは違反があると終了コード1を返すので、生成スクリプトを実行する前に通す。

| コマンド | 検査する内容 |
| --- | --- |
| `screen-quality-facts/scripts/check-skill-data.cjs --kind=case 入力JSON` | ケースIDの形式と重複、表示に必要な`title`・`scope`・`category`・`precondition`・`input`・`steps`・`expectedResult`の記入、ID参照の配列形式、`agreement`・`execution`・`verdict`・`selectionStatus`の語彙 |
| `scripts/case-status-vocabulary.cjs`（内部） | 状態の語彙定義。生成スクリプト`render-test-cases.cjs`も生成前に同じ定義で検査する |

- 状態の語彙は次のとおり。空文字は未記入として扱い、語彙外の自由記述は受け付けない。
  - `agreement`：確認待ち／合意済み／却下／保留
  - `execution`：未実行／実行済み／実行中／対象外
  - `verdict`：未判定／合格／不合格／保留
  - `selectionStatus`：対象／対象外／保留／未決
- 語彙を増やす場合は、この表と`assets/test-cases-template.json`、`scripts/case-status-vocabulary.cjs`を同じ変更でそろえる。表だけを直しても検査は変わらない。
- 同梱の`assets/test-cases-template.json`はCI（`skill-scripts`ジョブ）で検査している。テンプレートを編集したら、ローカルで`node .agents/skills/screen-quality-facts/scripts/check-skill-data.cjs --kind=case .agents/skills/pre-implementation/assets/test-cases-template.json`を実行する。
