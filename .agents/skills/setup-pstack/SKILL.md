---
name: setup-pstack
description: pstack がロールごとに使用するモデルと推論予算を設定する。利用可能なモデルを検出し、スキルのデフォルトを上書きする常時適用ルールを書き込む。/setup-pstack、「configure pstack models」、「pstack budget」の依頼、または pstack のモデル選択を変更する場合に使う。
---

# pstack をセットアップする

`~/.cursor/rules/pstack-models.mdc` に、ロールごとに pstack が使うモデルを設定する常時適用ルールを書き込む。

## 手順

### 1. 利用可能なモデルを検出する

このセッションで `Task` サブエージェントに渡せるモデルスラッグを列挙する。それが信頼できる情報源である。Cursor に、ユーザーが利用権を持つモデルを列挙する Models API または CLI もある場合は、網羅性のためそちらを優先する。検出できるモデルが1つもない場合は、利用可能なスラッグをユーザーに貼り付けてもらう。利用可能と確認できていない実際のスラッグを決して書き込まない。別名 `inherit-parent` と `auto` は、検出されたスラッグでなくても常に有効である。

### 2. 現在の状態を読み込む

デフォルトのロールとモデルの対応は、後述のステップ5に示すルール形式である。`~/.cursor/rules/pstack-models.mdc` がすでに存在する場合は読み込み、`# budget` 行とロールの値を現在の選択として扱う。存在しない場合は、デフォルトから始める。ステップ5にないロールの行（`hardest tasks`、`architect runners`、`reflect tooling`、`why investigators` など）は廃止されたロール由来である。削除する。

以前のデフォルトでは、別の Gemini モデル、次に `gemini-4-neon-high` がパネルの席を担当していた。したがって、ルール内でパネルロール（`arena runners`、`arena cross-judge pool`、`interrogate reviewers`）にある `gemini-4-neon-high`、または `gemini-4-neon-*` 以外の `gemini-4-*` の値は、古いデフォルトである。それぞれ `gemini-4-neon-xhigh` に置き換える。それ以外のレベルにある Gemini 4 Neon の項目はユーザーの選択なので、そのままにする。置き換えた項目をユーザーに伝える。

`# defaults: 3` 行がないルールは、古いセットアップに由来する。そのセットアップではすべてのロールに行を記述していたため、値の一部はユーザーの選択ではなく古いデフォルトである。ステップ3の前に、次の値を置き換える:

- `claude-fable-*` が1つ、`claude-opus-*` が1つ、`gemini-*` が1つ、順序を問わずちょうど1件ずつ含まれる `arena cross-judge pool` のリストは、そのロールのステップ5のリストに置き換える。Fable と Opus は同じベンダーなので、Fable の項目が審査できる対象なら Opus の項目も審査できた。
- `# budget: unlimited` 行は `large` にする。どのロールも `xhigh` を超えて実行されないためである。
- `# defaults: 2` 行もない場合、`grok-*` に一致するスラッグは古いスラッグである。`feature, refactoring`、`bug-fix`、`perf-issue`、`hillclimb`、`swarm workers` の各ロールでは、古いスラッグをそのロールのステップ5のデフォルトに置き換える。パネルロール（`arena runners`、`arena cross-judge pool`、`interrogate reviewers`）では、`claude-opus-*` が1つ、古いスラッグが1つ、順序を問わずちょうど1件ずつ含まれるリストを、そのロールのステップ5のリストに置き換える。それ以外のリストでは、各古いスラッグを `claude-opus-5-5-high-fast` に置き換える。

その他の値はすべてユーザーの選択として保持する。これには他のロールの古いスラッグ、および `inherit-parent` と `auto` の値すべてが含まれる。置き換えた値をユーザーに伝える。

### 3. 予算、対応表を作成して確認する

**(a) 予算を尋ねる。** 自由入力より AskQuestion を優先する。以下の3つの選択肢を、正確にこのラベルで提示する。ルールに現在の予算が記録されている場合はそれも示す。ルールがない場合は、`large` がスキルのデフォルトに一致すると伝える。

- `large — xhigh reasoning`
- `medium — high reasoning`
- `small — medium reasoning`

**(b) 適用する。** スキルのデフォルトから作業用の対応表を作り、再実行時には、ファミリー、リスト、または別名（`inherit-parent`、`auto`）を通じて変更したロールを維持する。ファミリーとは **arena** スキルの Phase A で定義されている分類であり、Fable は独立したファミリーである。各ロールには目標 effort があり、これはそのロールのデフォルト effort を予算に応じて変更したものになる。`large` は変更せず、`medium` は1段階下げ、`small` は2段階下げる。段階は `xhigh` > `high` > `medium` > `low` の順である。どのロールも `xhigh` を超えて実行せず、最下段を目標とする場合はそのまま維持する。ほとんどのデフォルトは `xhigh` で、各予算ラベルはそれらが何段階になるかを示している。パネル項目も含め、ロール内の実際のスラッグはすべて、そのロールの目標に effort トークンを合わせる。effort トークンは最後のトークン、または末尾に `fast` がある場合はその1つ前のトークンである。変更結果が検出済みスラッグでない場合は、同じファミリーで目標以下の最も高い effort の検出済みスラッグを使い、それもなければ選択が必要なロールとしてマークする。`inherit-parent` と `auto` は変更しない。したがって、`medium` は `claude-opus-5-5-xhigh-fast` を `claude-opus-5-5-high-fast` に、`claude-opus-5-5-high-fast` を `claude-opus-5-5-medium-fast` に変更し、`small` はそれらをそれぞれ `claude-opus-5-5-medium-fast` と `claude-opus-5-5-low-fast` にする。Opus 5.5 は常に `-fast` スラッグで実行されるため、すべての Opus 5.5 の値は `-fast` で終わる。Fable 5.2 と Gemini には fast スラッグがないので、決して追加しない。Gemini 4 Neon のスラッグは `low` から `xhigh` までで、`max` と `fast` のスラッグはない。そのため、その席には最上位の `gemini-4-neon-xhigh` を使う。パネルロールの Gemini 4 Neon 項目は独自の目標を受け取り、その目標は予算に応じて `xhigh` から変化する。したがって `large` は `gemini-4-neon-xhigh` のまま、`medium` は `gemini-4-neon-high`、`small` は `gemini-4-neon-medium` を設定する。

**(c) ロールを提示して確認する。** すべてのロールとそのモデルを表示し、検出済み一覧にない実際のスラッグには選択が必要であることを示す。ステップ2で削除した各行も一覧にする。そのまま受け入れるか、特定のロールを変更するかを尋ねる。選択肢には、`xhigh` 以下の検出済みモデルに加えて、`inherit-parent` と `auto`（どちらも「このロールは親チャットモデルで実行する」という意味であり、Auto ユーザーが Auto のままでいられる）を提示する。自由入力より AskQuestion を優先する。パネルロール（`arena runners`、`interrogate reviewers`）の値はリストであり、別名の項目も含め、項目ごとにサブエージェントが1つ実行されるため、リストの長さが並列実行数を決める。`arena cross-judge pool` もリストだが、Arena が起動する審査員は1人である。親とは異なるベンダーの値だけをリスト順に試すため、優先順位順に並べる。Fable と他の Claude モデルは同じベンダーである。`inherit-parent` または `auto` の値は審査に使われない。`swarm workers` は、race または比較によって各 arm に別モデルが割り当てられない限り、すべての worker のデフォルトモデルとなる。

### 4. 検証する

書き込む実際のスラッグはすべて、検出済み一覧にあり、`xhigh` 以下でなければならない。`inherit-parent` と `auto` は常に有効である。選択した実際のスラッグが利用できない場合は停止し、もう一度ユーザーに尋ねる。

### 5. ルールを書き込む

`~/.cursor/rules/pstack-models.mdc` に、`alwaysApply: true`、`# defaults: 3` 行、選択したラベルとそのラベルが示す effort を含む `# budget` 行、および poteto-mode と同じロール名を使ったロールごとの行を書き込む。再実行時に冪等性を保つため、ファイル全体を上書きする。形式:

```yaml
---
description: pstack per-role model choices (overrides skill defaults)
alwaysApply: true
---
# pstack model configuration. One line per role. Delete a line to fall back to the skill default.
# `inherit-parent` or `auto` as a value: the role runs on the parent chat model (omit Task `model` and spawn `generalPurpose`). Alias entries in a panel list still count toward its fan-out.
# defaults: 3
# budget: large (xhigh)
feature, refactoring: claude-opus-5-5-xhigh-fast
bug-fix: claude-opus-5-5-xhigh-fast
perf-issue: claude-opus-5-5-xhigh-fast
hillclimb: claude-opus-5-5-xhigh-fast
judgment and prose: claude-opus-5-5-xhigh-fast
arena runners: claude-fable-5-2-high, claude-opus-5-5-high-fast, gemini-4-neon-xhigh
arena cross-judge pool: claude-opus-5-5-high-fast, gemini-4-neon-xhigh
swarm workers: claude-opus-5-5-high-fast
interrogate reviewers: claude-fable-5-2-high, claude-opus-5-5-high-fast, gemini-4-neon-xhigh
```

### 6. 確認する

ルールを書き込んだことと、新しいセッションに適用されることをユーザーに伝える。このスキルを再実行すると更新できる。

### 7. 検証スキルを提案する（任意）

実アプリを操作して証明する方法（`verify-*` スキル、または既存のハーネス）がプロジェクトにあるか確認する。なければ一度だけ次のように提案する: 「エージェントがユーザーのように実アプリを操作して変更を証明できる、プロジェクトローカルな検証スキルが必要ですか? `/create-verification-skill` で生成できます。」はいの場合は `/create-verification-skill` を呼び出す（pstack のインストール先に応じて、ワークスペース、ユーザー、またはプラグインから解決する）。いいえの場合は無理に勧めず、次に進む。

### 8. 形式検証スキルを提案する（任意）

コードに対してモデルチェッカー、証明、または別の検証器を実行する形式検証スキルが、すでにプロジェクトにあるか確認する。なければ一度だけ次のように提案する: 「テストが到達するケースだけでなく、対象範囲内のあらゆるケースでコードの重要な性質を証明できる、形式検証スキルが必要ですか? `/create-formal-verification-skill` で生成できます。」はいの場合は `/create-formal-verification-skill` を呼び出す（pstack のインストール先に応じて、ワークスペース、ユーザー、またはプラグインから解決する）。いいえの場合は無理に勧めず、次に進む。
