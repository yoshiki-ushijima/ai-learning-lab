---
name: show-me-your-work
description: "長時間または無人で行う作業のレビュー可能な判断記録を保つ。判断ごとに（何を、なぜ、証拠、結果）を記録するTSVログを使う。通常はローカルに置き、レビュー担当者が成果を信頼するために記録が必要な場合はコミットする。/show-me-your-work、自律的または複数フェーズの実行、時間をおいて人間がレビューする作業に使う。"
disable-model-invocation: true
---

# Show me your work

正本となるログを1つ保つ。

## 形式

判断ごとに1行の単一TSVファイル。セル内は1行に保つ。

`references/decision-log-template.tsv`（ヘッダー行）をコピーして、空のログを始める。列:

- **ts.** ISO8601形式のタイムスタンプ。
- **phase.** フェーズまたは作業ストリーム。
- **decision.** 選択または実施したことを1行で記述。
- **why.** 理由を平易な言葉で記述。原則が判断を導いた場合は、専門用語のタグではなく、平易に説明する。
- **evidence.** 証明となるリンクまたはパス。コミットSHA、PR番号、`file:line`、成果物、トレース、スクリーンショットのパスなど。段落は書かない。
- **result.** 結果または述語の状態。`tests green`、`reverted`、`pixel-diff 0`、`INCONCLUSIVE`、`open`。

レビュー担当者が一目で読めるよう、平易に書いた例。

<!-- markdownlint-disable MD010 -->

```tsv
ts	phase	decision	why	evidence	result
2026-05-24T09:02:00Z	frame	counted the work first, about 100 components and roughly 75 hours	wanted to know the size before starting a long run	commit 3a9f1c2	found 5 things to sort out before starting
2026-05-24T09:40:00Z	harness	took screenshots of the old version before changing anything	so we can compare old against new and catch any visual change	scripts/snapshot.sh, baseline/	saved 120 reference screenshots
2026-05-24T11:15:00Z	widget	moved the widget styles over without changing how it looks	keep the change small and the result identical	commit 7c21e0a, pixel-diff 0	looks identical, tests pass
2026-05-24T12:30:00Z	widget	threw out a helper's work because its screenshots were blank	checked the real files instead of trusting its summary	worktree reset	reverted, tightened the instructions for next time
```

<!-- markdownlint-enable MD010 -->

## 1行を記録する

各項目は同僚に話すように書く。平易な言葉で具体的な行動を示し、AIらしい表現や抽象的な専門用語は避ける（ログの文面にも **unslop** スキルを適用する）。補助スクリプト `scripts/log.sh <logfile> <phase> <decision> <why> <evidence> <result>` を使う。スクリプトは `ts` を付け、初回にヘッダーを書き、余計なタブや改行を取り除き、`=`, `+`, `-`, `@` で始まるセルの先頭にシングルクォートを1つ付ける。単純に `printf` で行を追加してもよいが、セルが生成テキストまたはユーザー提供テキストの場合は同じバイトに注意する。

すべての操作ではなく、判断点とチェックポイントを記録する。選択した分岐、検証を終えた単位、判断を変えた要因を伴う方針変更や差し戻し、明らかになったブロッカー、修正したゲートなど。ループ実行では反復ごとに1行。些細で自明なことは省く。

1回の実行は1つのエージェント会話であり、後続ターンとその要約を含む。再開や代理エージェント、新しいチャットは新たな実行。既に行があるログに追加する実行では、その実行の最初の行のフェーズを `start` とし、他の実行の `start` 行の後に追加する最初の行も同様。後のターンで同じログに戻る実行は、別の実行が書き込んだかどうかを確かめるため、最初に末尾の行を読む。`start` 行は、その実行が書かなかった直前の行の `ts` 範囲を記し、証拠にはエージェントIDなどその実行を示すものを記載する。`start` フェーズを他の目的に使わない。

## 保存場所

デフォルトでは、ログはコミットしない作業用成果物。作業ディレクトリでは `decisions.tsv`、複数の取り組みが同時進行なら `.audit/<task-slug>.tsv` に置き、gitの対象外にする。

レビュー担当者が証跡を信頼するために必要なほど意欲的な作業の場合に限り、コミットする。

## 規則

- 追記のみ。判断を誤った場合は、それを置き換える新しい行を追加する。履歴を編集または削除しない。
- 手作業の一度限りのものより、コミット済みスクリプトで生成された証拠を優先する（**encode-lessons-in-structure** 原則スキル）。

## 会話ログと照合する

作業を引き渡す前に、実行の最後にログが事実を記録しているか確認する。この実行のトランスクリプトを、アクティブなワークスペースの `agent-transcripts/` ディレクトリで読む（システムプロンプトにパスが記載されている）。`~/.cursor/projects/*/` の全体をglobしない。無関係な非公開チャットを読むことになる。この実行の行を、実際に起きたことと照合する。各区間は、この実行の `start` 行（ログを新規作成した場合は最初の行）から始まり、別の実行の次の `start` 行までとする。

- 各行が実際の判断または行動に対応するか確認する。
- 証拠が解決可能で、行に記された主張を示すか確認する。
- 作業の進路に影響した分岐、方針変更、中止した方法でログに記録されていないものがあれば、欠落である。追加する。

ログを修正し、説明を修正しない。監査では、作り話の行であっても行の編集や削除はしない。この実行の区間外にある行は確認しない。この実行の作業により、他の区間に誤りがあると分かった場合は、誤った判断と同じ方法で置き換える。

判断にも実際の行動にも対応しない行、または主張や証拠が誤っている行を監査で見つけた場合は、それを置き換える行を追加する。実際に起きたことと、解決可能な証拠へのポインターを記録する。この監査では履歴を編集したり削除したりしない。

## ログのクロスモデルレビュー

引き渡し前に、作業を実施したものとは別のベンダーのモデルを使うサブエージェントを起動する。自己レビューでは代替できない。サブエージェントは監査証跡と実行のトランスクリプトを読み、ユーザーが注意すべき点を指摘する。作業をやり直すのではなく、最適でない点やリスクがないかを調べる。**poteto-mode**スキルのSubagentsセクションに従い、タスクに合わせて推論レベルを選ぶ。

- 証拠が弱い、または欠けている判断。
- 検証の省略、またはトランスクリプトに証拠がないのに実施済みと報告された検証。
- 後から見ると危険に思える選択（拙速、スコープ拡大、症状の取り繕い）。
- ざっと読むだけではユーザーが見落とす可能性のある欠落。

証跡を作成した各実行の返信には、必ず「Attention」セクションを付ける。レビュー担当者のモデルを単独行で示す（`reviewed by <model>`）。続けて各指摘を該当する行または箇所に紐づけて列挙する。「No flags」も有効な値。ただしモデル名は省略しない。

## ログをレビューする

上から読み、証拠の参照先をたどって確認する。GitHubはコミット済みTSVを表として表示する。`column -s$'\t' -t decisions.tsv` を使うと端末で整形表示できる。

## このスキルの構成

他のスキルは、独自の形式を作る代わりに監査証跡をここに記録する。このスキルを名前で参照し、列を再掲せず、形式はこのスキルに任せる。
