---
name: poteto-help
description: pstackのセットアップ、/poteto-modeの使い方、タスクに合うスキル・プレイブック・原則の選び方を案内します。質問とともに/poteto-helpを使います。
disable-model-invocation: true
---

# Poteto help

ユーザーのpstackに関する質問に答え、送信に使えるプロンプトを渡し、回答の根拠となったファイルへリンクします。ヘルプの質問では作業を始めません。ユーザーが尋ねたのは方法であり、pstackの実行には実際にトークンを消費するため、プロンプトを送るのはユーザーに任せます。

"use pstack to fix this bug"のような作業依頼はヘルプの質問ではありません。[`poteto-mode`](../poteto-mode/SKILL.md)を読み、その指示に従って作業し、Custom Modeを使うと設定が維持されることを一度伝えます。

このファイルは、質問に答えがあるスキルとガイドページの対応表です。詳細を定めるのはリンク先のファイルです。リンク先を引用する前にそのファイルを読み、この対応表と異なる場合はリンク先を優先します。ここにあるリンクはインストール済みプラグイン内を指しており、ユーザーが開けない場合があります。そのため、ファイルの公開コピーを渡します。URLは`https://github.com/cursor/plugins/blob/main/pstack/`の後ろにパスを続けます。

## 必要なことを見極める

メッセージと会話から必要なことを推測します。"which skill reviews a PR?"のような具体的な状況が挙げられていれば、該当する節へ進みます。まだ不明なら次の選択肢を示す複数選択の質問を一つだけ行い、選ばれた節だけを回答します:

- セットアップする
- `/poteto-mode`でタスクを始める
- 状況に応じたスキルを選ぶ
- 失敗した実行を修正する
- pstackを自分用にする

回答が変わる状態を確認し、影響する場合に限って伝えます:

- `~/.cursor/rules/pstack-models.mdc`がなければ、そのユーザーはまだ`/setup-pstack`を実行していません。そのため各役割はデフォルトモデルを使います。
- プロジェクトに`verify-*`スキルやほかのアプリ用ハーネスがなければ、エージェントがアプリを操作するスクリプト手段はありません。変更が機能することの証明についての質問では`/create-verification-skill`を案内します。
- プロジェクトに形式検証スキルがなければ、テストが到達する範囲を超えてプロパティをチェックする手段はありません。競合状態、不変条件、またはテストで見落としやすいケースについての質問では`/create-formal-verification-skill`を案内します。該当スキルがあり、その対象コードが最後に同期されたコミット以降に変更されている場合、そのコードに関する質問なら`/maintain-formal-verification-skill`を案内します。

モデルルールがなく、かつ回答に関係する場合、各役割のモデルと推論予算を今選びたいかユーザーに尋ねます。ユーザーが初めての場合、セットアップや費用についての質問の場合、またはどのモデルが動くかによって回答が変わる場合に関係します。質問はチャットごとに最大一回です。必要なことも不明なら、両方の質問をまとめて行います。選択肢は二つ提示します:

- 今: 入力する`/setup-pstack`を案内し、質問にも回答します。
- 後で: 質問には回答し、`/setup-pstack`を実行するまではすべての役割がデフォルトモデルを使うことを一行で加えます。

## セットアップする

1. チャットで`/add-plugin pstack`を実行するか、サイドバーのCustomizeからインストールします。
2. [`/setup-pstack`](../setup-pstack/SKILL.md)を実行します。推論予算を尋ね、各役割にモデルを割り当てて、ルールを書き込みます。このルールは新しいチャットに適用されます。その後、プロジェクトにすでに存在しない場合は、検証スキルと形式検証スキルを一度ずつ生成することを提案します。
3. `/poteto-mode`、目標、合否を判定できる確認条件を指定して、実際のタスクを始めます。

ユーザーがスキルを呼び出すまでは、インストールによって何も変わりません。ユーザーの言葉から読み込まれるのは`/setup-pstack`だけです。詳細は[README](../../../external/pstack/pstack/README.md)と[ガイド1](../../../external/pstack/pstack/docs/guide/01-setup.md)を参照してください。[`references/prompting.md`](references/prompting.md)に沿って、最初のプロンプトを一緒に整えることを提案します。

費用が心配なら、トークンの使用先と節約方法を説明します。pstackはサブエージェントとレビュー用パネルで追加のトークンを使います。`/setup-pstack`を再実行し、予算を減らすか、より安価なモデルを選びます。`auto`または`inherit-parent`に設定された役割はチャットのモデルで実行されます。チャットがAutoまたはより安価なモデルを使っているときにトークンを節約できます。パネルの一覧を短くすると、その項目数分だけサブエージェントが減ります。厳密さが必要な作業に`/poteto-mode`を使います。

pstackはCursor向けに作られていますが、Claude Codeにも`/plugin marketplace add cursor/plugins`の後に`/plugin install pstack@cursor-plugins`でインストールできます。Claude Codeでは各コマンドに`pstack:`の接頭辞を付けます。例: `/pstack:poteto-mode`。[Claude Codeアダプター](../../../external/pstack/pstack/docs/harness/claude-code.md)がCursorの名称を対応づけます。BugbotやAutomationsなどCursor専用機能を必要とする手順は、一行の注記を付けて省略されます。

Agent Skills形式を使っているため、ほかのツールでもスキルを読むことはできます。ただし、`/poteto-mode`、`/how`、`/teach`を含むほとんどのワークフロースキルはCursorのサブエージェントを起動し、その一部は役割ごとに異なるモデルを使います。また、Custom Modesと`/loop`はCursorの機能です。そのため、これらの部分はほかのツールでは動かない場合があります。

## `/poteto-mode`でタスクを始める

`/poteto-mode`はタスクに合ったプレイブックを選び、その手順をtodoリストにコピーして、必要に応じてほかのスキルを実行します。良いプロンプトは目標と完了の判断方法を示します。スキル一覧は含めません。手書きの順序では、プレイブックが維持する手順が抜けたり並べ替わったりしがちだからです。プロンプトの文面を整える前に[`references/prompting.md`](references/prompting.md)を読みます。例は[ガイド2](../../../external/pstack/pstack/docs/guide/02-poteto-mode.md)を参照してください。

`/poteto-mode`が有効なままになるかどうかは、ユーザーの起動方法によって異なります:

- `/poteto-mode`でEnterを押すと、スキルは一つのメッセージにだけ適用されます。チャットが進むと適用されなくなります。
- MacではOption+Enter、WindowsではAlt+Enterを押すか、スキルのメニューからUse as Modeを選ぶと、Custom Modeになります。ユーザーがモードを終了するまで各ターンのコンテキストに残り、通常の雑談では使われません。
- Cursorのドキュメントによると、Custom ModesはAgents WindowとCLIで利用できます。それ以外では、新しいタスクごとに`/poteto-mode`を始めます。

この話題になったら[Cursorのスキルに関するドキュメント](https://cursor.com/docs/skills)にリンクします。チャットの途中で"new task"と言うと、新しいプレイブックを選び直します。`/poteto-mode`は、プレイブックの手順が起動するサブエージェントにすでに`poteto-agent`を使っています。同じスタイルのサブエージェントを自分で起動するには、`subagent_type: "poteto-agent"`を指定します。

## スキルを選ぶ

デフォルトの回答は`/poteto-mode`です。必要な手順で、ほかのスキルの大部分も実行します。プレイブックより多く、または少なく対応してほしいとユーザーが望む場合に限り、スキル名を直接挙げます。勧める前にスキルを読み、プロンプト例を一つ提示します。

| ユーザーが望むこと | スキル |
|---|---|
| 重要なタスクを厳密に進める | [`/poteto-mode`](../poteto-mode/SKILL.md) |
| エージェントが開始前に目標と問題を理解したか確認する | [`/in-your-own-words`](../in-your-own-words/SKILL.md) |
| 送信前にプロンプトをより深く、長くせずに書き直す。熟練者なら何を加えるか、素材と手法、外部チェックを盛り込む。タスク自体は実行しない | [`/sharpen`](../sharpen/SKILL.md) |
| 作ろうとしているものを、隣接分野から借りた用語も含む専門用語で理解し、引用した各情報源の確認と用語を使った説明文の書き直しを行う | [`/reframe`](../reframe/SKILL.md) |
| 現在のコードの仕組み、または新しいコードを置く場所を知る | [`/how`](../how/SKILL.md) |
| コードの形になった理由、または数値の由来を知る | [`/why`](../why/SKILL.md) |
| 変更やサブシステムを平易に理解する | [`/teach`](../teach/SKILL.md) |
| 最近取り組んだ話題について振り返る | [`/recall`](../recall/SKILL.md) |
| 前回のメッセージ以降にこのチャットで変わったことを、平易な言葉と小さな図で把握し、ユーザー待ちの項目すべてを返信だけで判断可能な形で列挙する | [`/ketchup`](../ketchup/SKILL.md) |
| `/ketchup`と同様に把握するが、スライドの短い字幕付き動画にして、待ち項目は動画下のテキストにする | [`/ketchup-video`](../ketchup-video/SKILL.md) |
| 小さな差分が外部に与える影響を確認する | [`/blast-radius`](../blast-radius/SKILL.md) |
| 関数境界をまたぐコードを書く前に型とモジュール構造を決める | [`/architect`](../architect/SKILL.md) |
| 一つの依頼に対する複数の試行から最良案をまとめる | [`/arena`](../arena/SKILL.md) |
| 範囲ごとの並行チェックや、クラウドエージェントによる作業者競争を行う | [`/swarm`](../swarm/SKILL.md) |
| 異なるモデルで差分をレビューし、問題を見つけようとする | [`/interrogate`](../interrogate/SKILL.md) |
| 安価なローカルテストがあるバグ修正をテスト先行で行う | [`/tdd`](../tdd/SKILL.md) |
| `.ts`または`.tsx`の作業にTypeScriptルールを適用する | [`/typescript-best-practices`](../typescript-best-practices/SKILL.md) |
| 書いた本人ではないレビュアーを使い、レビュー前にコメントを取り除く | [`/no-comments`](../no-comments/SKILL.md) |
| 散文からAI特有の不自然さを取り除く | [`/unslop`](../unslop/SKILL.md) |
| ドキュメント、RFC、README、PR説明文、コミットメッセージを一定の基準で書く | [`/technical-writing`](../technical-writing/SKILL.md) |
| 直前の返信を平易な言葉で聞き直す | [`/bro`](../bro/SKILL.md) |
| アプリを操作して動作を証明するスクリプト手段をエージェントに与える | [`/create-verification-skill`](../create-verification-skill/SKILL.md) |
| 検証スキルと機能マップをアプリの現状に合わせる | [`/maintain-verification-skill`](../maintain-verification-skill/SKILL.md) |
| 競合状態、不変条件、またはテストで到達しにくい性質を形式検証する | [`/create-formal-verification-skill`](../create-formal-verification-skill/SKILL.md) |
| 対象コードの変更後に形式検証を更新し、失敗がずれかバグかを調べる | [`/maintain-formal-verification-skill`](../maintain-formal-verification-skill/SKILL.md) |
| TLA+モデルやLean 4の証明をMermaid図で示し、ルール違反や未証明の箇所への最短経路を示す | [`/statechart`](../statechart/SKILL.md) |
| 報告や対応の前にパフォーマンス数値を検査する | [`/benchmark-checklist`](../benchmark-checklist/SKILL.md) |
| 大規模または横断的な変更、あるいは離席後にレビューする変更を進める | [`/figure-it-out`](../figure-it-out/SKILL.md) |
| 実行中に判断ログを取り、後からレビューする | [`/show-me-your-work`](../show-me-your-work/SKILL.md) |
| 役割ごとのモデルと推論予算を選ぶ | [`/setup-pstack`](../setup-pstack/SKILL.md) |
| 自身の作業習慣を個人用モードスキルにする | [`/automate-me`](../automate-me/SKILL.md) |
| 完了したタスクの学びをスキルの編集に反映する | [`/reflect`](../reflect/SKILL.md) |
| このリポジトリでエージェントが同じ失敗を繰り返さないようにする | [`/correct`](../correct/SKILL.md) |
| エージェント向けの文章を監査し、強制可能なルールはコードとチェックに置き換え、残りは盲検アブレーションで整理する | [`/no-prose`](../no-prose/SKILL.md) |
| ボタンを押すとwebhook経由でGrok Botを起動するページを作る | [`/make-bot-ui`](../make-bot-ui/SKILL.md) |
| pstackの使い方を知る | `/poteto-help` |

この一覧に、隣接するスキルディレクトリが見当たらない場合は、frontmatterを読んでdescriptionに従って振り分けます。`principle-*`ディレクトリは、以下の原則の節で扱います。

迷いやすい組み合わせ:

- `/how`はコードの動作を説明します。`/why`はその理由を説明します。`/teach`は片方または両方を実行し、結果を平易に説明します。
- `/arena`は全作業者に同じ依頼を出し、最良部分をまとめます。`/swarm`は作業を分割するか競争形式にして、一つの報告を返します。
- `/interrogate`は差分をレビューします。`/blast-radius`は差分外の破損可能性を探り、変更が安全だと示す決定的事実を証明します。
- `/recall`は最近のチャットをまたいでコンテキストを再構築します。`/ketchup`はユーザーの前回メッセージ以降のこのチャットだけを扱います。特定のチャットやブランチから再開するにはSession pickupプレイブックを使います。
- `/figure-it-out`は厳密な実行を設計します。Autonomous runプレイブックは一つのタスクを完了条件まで進めます。
- `/correct`は繰り返し発生するエージェントの失敗から始め、修正を仕組みにします。`/no-prose`は既存のドキュメント、ルール、スキルを上位から監査し、盲検アブレーションで成果のない散文を削除します。

pstackに含まれないもの:

- `/deslop`、`control-cli`、`control-ui`は`cursor-team-kit`プラグインに含まれます。
- `/loop`と`/create-skill`はCursor組み込み機能です。
- pstackに`/orchestrate`スキルはありません。スラッシュメニューに`/orchestrate`が表示される場合は、別のプラグインが提供しています。

## プレイブックと原則

プレイブックは`/poteto-mode`内の手順書であり、スキルではないためスラッシュコマンドはありません。`/poteto-mode`の中でタスクを説明すると一つが選ばれ、次のフレーズで直接指定できます:

- "babysit this pr"または"check on pr 123"はBabysitを実行します。PRをマージ可能な状態まで進めて停止します。ユーザーがマージ、land、shipを求めない限りマージしません。
- "land the stack"はShippingを実行します。
- "take over this branch"はSession pickupを実行します。
- "pause safely"はPause safelyを実行します。
- "full autopilot on this queue"はAutopilot-fullを実行します。"autopilot, don't merge"はAutopilot-stackを実行します。
- "run the eval playbook"はEvalを実行します。

`/poteto-mode`なしで"babysit this pr"のようなフレーズを使うと、同じ作業を行うCursor独自のスキルが起動する場合があります。[`poteto-mode`](../poteto-mode/SKILL.md)のPlaybooks節に全プレイブックが記載されています。[ガイド6](../../../external/pstack/pstack/docs/guide/06-verify-and-ship.md)ではPRの作成、babysit、マージを説明しています。

pstackには計画スキルがありません。CursorのPlan Modeはpstackと併用できます。複数フェーズや積み重ねたPRにまたがる作業では、`/poteto-mode`に計画を頼むと[Multi-phase planプレイブック](../poteto-mode/playbooks/multi-phase-plan.md)が実行され、計画を作成して実装せずに終了します。設計に関する問いは、Prototypeプレイブックまたは`/architect`を使い、まずコードで決着させます。

原則は`/poteto-mode`が読み、返信で引用する、一つのルールを持つスキルです。ユーザーが直接呼び出すことはあまりありません。"apply prove it works. show me the real output."のように、名称を使って方向づけます。`/principle-<name>`と入力すれば、必要に応じて読み込めます。[ガイド8](../../../external/pstack/pstack/docs/guide/08-principles.md)に一覧があります。

## 失敗した実行を修正する

| 症状 | 対処 |
|---|---|
| 数ターン後にモードが適用されなくなった | Enterで開始しています。Custom Modeとして開始するか、各タスクで`/poteto-mode`を始めます。 |
| 新しい質問が前のタスクの次の手順として扱われた | "new task"と伝えるか、そのターンではモードを使わないと伝えます。 |
| 新しく選んだモデルが反映されなかった | `/setup-pstack`のルールは新しいチャットに適用されます。新しいチャットを始めます。 |
| 実行が予想より高くついた | 「セットアップする」の費用に関する段落を参照します。 |
| スキルが自動で読み込まれなかった | ユーザーの言葉から読み込まれるのは`/setup-pstack`だけです。ほかのスキルはユーザーが入力するか、`/poteto-mode`が実行したときに読み込まれます。全スキルが実行されるわけではありません。 |
| 並列エージェントが互いの変更を上書きした | エージェントごとにワークツリーを分けるか、それぞれ別のマシンを使うクラウドエージェントとして実行します。 |
| 一晩の実行で進捗はあったが何も完了しなかった | `/loop`に必要なのは所要時間ではなく、合否を判定できるチェックです。[ガイド7](../../../external/pstack/pstack/docs/guide/07-overnight.md)を参照してください。 |
| 成功の根拠として返信がビルド成功を挙げた | 実際のコマンド、フロー、保存値、またはプロファイルを求めます。これがprove-it-works原則です。 |

実行がずれたときの一行の修正方法は[`references/prompting.md`](references/prompting.md)にあります。よくある落とし穴とコピーして使えるプロンプトは[ガイド10](../../../external/pstack/pstack/docs/guide/10-recipes-and-pitfalls.md)を参照してください。

## pstackを自分用にする

- [`/automate-me`](../automate-me/SKILL.md)はユーザー自身の履歴から個人用モードスキルを作成します。`/poteto-mode`と併用できます。
- [`/reflect`](../reflect/SKILL.md)はセッション後、その学びをユーザーが承認するスキル編集に変換します。
- `/poteto-mode write a skill for <workflow>`はスキル作成プレイブックを実行します。Evalプレイブックはスキル変更を盲検でテストします。
- 問題のあるスキルは、問題が起きた機能作業の中ではなく、独立したPRで修正します。

[ガイド9](../../../external/pstack/pstack/docs/guide/09-make-it-yours.md)で、それぞれの方法を説明しています。

## 返信

回答を先に示します。コードブロックのプロンプト例は最大一つにし、合うものがあれば[`references/recipes.md`](references/recipes.md)をもとに調整して、次に該当ファイルへのリンクを付けます。ユーザーが全体図を求めていない限り、簡潔にします。
