# 品質確認画面の共通フォーマット

ログインの品質確認画面を基にしたHTMLテンプレートから、毎回同じ項目・順序の入口を作る。共通の見出しは「機械収集したケースと検証記録」「カバレッジ結果」「設計と確認ケース」「変異テストの結果」「プロパティベーステストの結果」「実行・レビューの記録」「画面画像の記録」「未収集・確認が必要な事項」。フロントエンドとバックエンドの詳細、設計・確認ケース、ケース別記録・変異・レビュー・指摘も固定項目とする。

## 入力と生成

1. [データのひな形](../assets/screen-quality-report-data.template.json)を対象の新規フォルダーにコピーし、出典に基づく値を記入する。既存ファイルを上書きしない。`screenName`は表示する画面名全体、`identifiers`は実在するID、`collectedDate`は資料を収集した日付（`YYYY-MM-DD`）。既存の収集結果を再利用する場合は、生成日へ置き換えず、その結果の収集日を使う。
2. `navigation`、`facts`、`coverage`、`design`、`records`の各項目には、プロジェクトルートからのファイルパスを文字列で指定する。補足が必要なら `{"path":"実在するファイルへのパス","note":"対象範囲や出典時点"}` を使う。パスにアンカーを付けられる。リンク先は存在するプロジェクト内ファイルだけを指定する。`metrics`には[機能別の件数・STEP集計](metrics.md)で作成したJSONを指定する。`ai-learning-lab`では集計スクリプトが未対応のため`null`とし、未確認として表示する（[ローカル手順](ai-learning-lab.md)）。
3. 値が不明なら `null`、未収集・未実施などを区別するときは `{"status":"未収集","reason":"理由"}` の形で指定する。状態は「未確認」「未収集」「未実施」「対象外」のいずれかとし、「対象外」には理由を必須とする。項目自体は削除しない。
4. `images`には `{"path":"画像のパス","label":"画像の状態","recordedDate":"YYYY-MM-DD"}` を必要な数だけ指定する。画像の記録日が不明なら `recordedDate` は `null`。画像がなければ空配列とする。`openItems`には出典に基づく未収集・確認事項を文字列で記入する。空配列の場合は「未確認」と表示する。
5. プロジェクトのルートから、作成したJSONと出力先を指定して実行する。収集結果の作成には[事実収集](collection.md)を先に使う。AIProjectでは `skills/screen-quality-facts/...`、`ai-learning-lab` では `.agents/skills/screen-quality-facts/...` を使う。

   ```powershell
   node .agents/skills/screen-quality-facts/scripts/render-screen-quality-report.cjs 'docs/設計書/品質確認用画面/<機能名>/report-data.json' 'docs/設計書/品質確認用画面/<機能名>/index.html'
   ```

   AIProjectで実行する場合は、スクリプトのパスだけを `skills/screen-quality-facts/...` に置き換える。

HTMLの見出しと項目を機能ごとに作り直さず、出典と状態のみ変更する。

## 生成前の検査

資料を生成する前に、必須項目と状態語彙を機械で確認する。違反があると終了コード1を返すので、生成スクリプトを実行する前に通す。

```powershell
node .agents/skills/screen-quality-facts/scripts/check-skill-data.cjs --kind=report 'docs/設計書/品質確認用画面/<機能名>/report-data.json'
```

- 検査するのは、上に挙げた必須キーと固定キーの欠落・未知キー、参照（パス文字列・`path`と`note`・`status`と`reason`・`null`）の型、`collectedDate`の`YYYY-MM-DD`、`images`・`identifiers`・`openItems`の配列、`testResults`の両方の層、状態の語彙と`対象外`の理由。
- 状態の語彙は「未確認」「未収集」「未実施」「対象外」の4つで、定義は`scripts/report-status-vocabulary.cjs`にある。生成スクリプト`render-screen-quality-report.cjs`も同じ定義を読み込む。語彙を増やすときは、この文書の列挙と定義ファイルを同じ変更でそろえる。
- 同梱の`assets/screen-quality-report-data.template.json`はCI（`skill-scripts`ジョブ）で検査している。テンプレートを編集したら、ローカルで上記のコマンドを`--kind=report`のままテンプレートへ実行する。
生成器は文字列のエスケープとパスの存在を確認し、同じ内容は再利用する。内容の異なる既存HTMLは上書きしない。認証情報や入力本文を含む可能性のある記述は受け付けないが、完全な検出はできないため、共有前に人が確認する。出典のパス・範囲・日時や未収集の理由を推測で埋めない。

## テスト結果の入力

`testResults`は`mutation`と`property`を持ち、それぞれ`frontend`/`backend`を指定する。未収集はnull、理由を示す場合は`{"status":"未実施","reason":"理由"}`を使う。旧データのtestResults省略は未収集として表示し、他画面の結果を自動転用しない。

結果ありの場合は`{"path":"プロジェクト内の出典JSON","format":"形式","scope":"測定対象","note":"時点・制約"}`を指定する。数値を表示用データへ転記せず、[抽出・表示処理](../scripts/render-test-results.cjs)が出典の許可属性だけを読む。現行対応形式は変異レビューJSONの`stryker-review`（stryker.total/counts）、`pit-review`（pit.total/killed等）、Stryker生レポートの`stryker-raw`（files[].mutants[].status）、生成テストの実行記録`property-verification`（tool/status/viewpoints/propertyTestsまたはproperties/trialsPerRun/seed/validation.alternateSeed）。`stryker-raw`は実行日時・作業IDをレポートから取得できない場合に「未記録」と表示し、件数だけを集計する。追加形式は実際の原資料に合わせ、欠測・失敗・型不正と再現性を検証してから対応する。

WORK等の記録識別子・recordedAtを併記し、未記録の内訳は「未記録」と表示する。`stryker-raw`で元レポートに日時・作業IDがない場合は、ファイルの更新日時や収集日時を実行日時として代用しない。生成試行数は1実行の数で、別seedの回数を暗黙に加算しない。再現コマンド、反例、詳細な内訳は結果正本と開発資料への参照で補う。

ユーザーが既存画面の更新を依頼したときは新しいファイルへ生成・点検した後、更新対象のHTMLを差し替える。生成器の意図しない上書き防止は維持し、依頼範囲外の画面や過去の結果正本は変更しない。

プロパティ結果には任意で`plan`（観点・ルールの資料）と`instructions`（実行・再現手順）のプロジェクト内パスを指定できる。反例の有無や制約は`note`と結果正本で示す。別seedの記録がない場合は「未記録」と表示する。
