# Bugbotのトリアージ

Babysitプレイブック（`../playbooks/babysit.md`）でBugbotまたはレビュー自動化のコメントを扱うときに、このリファレンスを使います。目的は、Bugbotを常に無視することではありません。すべてのコメントを必須のコード変更として扱うのをやめることです。

## 判断基準

各Bugbotスレッドに対し、対応する前に分類します:

- `fix`: コメントが、妥当と思われる正確性、セキュリティ、プライバシー、データ損失、認証、課金、移行、冪等性、競合、または出荷動作上の問題を示している。最も下位の担当PRで修正し、コミットSHAを添えて返信してスレッドを解決します。
- `dismiss`: コメントが、文書化された低リスクのノイズパターンに該当し、現在のコードやコンテキストからコード変更が不要だと証明できる。簡潔な理由を返信してスレッドを解決します。
- `ask`: コメントが新規、高重大度、セキュリティ・プライバシー・データ関連、または曖昧である。推測せずユーザーに尋ねます。

判断に迷ったら質問します。ノイズの多いコード品質コメントを見送るコストは小さい一方、実際のデータまたはセキュリティ上のバグを見送るコストは小さくありません。

## 学習済みパターンの形式

今後のパターンは次の形式で追加します:

```markdown
### <short pattern name>

- Confidence: candidate | recurring | strong
- Skip when: <conditions that must be true>
- Do not skip when: <risk boundaries>
- Example signal: <phrases or code context that identify the pattern>
- Source: <PR/comment URL or short historical note>
```

例が1、2件なら`candidate`を使います。実際に複数回却下したら`recurring`にします。パターンの範囲が狭く、繰り返し検証され、低リスクである場合に限り`strong`を使います。

## 繰り返し見られるスキップ候補

### 意図的なUIまたはデザインシステムの視覚変更

- Confidence: candidate
- Skip when: PRの説明、スクリーンショット、デザインレビュー、または近くのコードから視覚変更が明示され、Bugbotのコメントが共有される視覚的デフォルトの変更を言い直しているだけの場合。
- Do not skip when: PRが意図して変更していないアクセシビリティ、フォーカスの視認性、キーボード操作、色のコントラスト、またはコンポーネントAPI契約を指摘している場合。
- Example signal: フォーカス枠、ボタンのサイズ、間隔、共有コンポーネントの視覚的なデフォルトに関するコメントで、担当者が"intentional"または"intended"と返信するもの。

### Bugbotから見えない上位スタックまたはスタック内の利用箇所

- Confidence: candidate
- Skip when: Bugbotがエクスポート、コンポーネント、ヘルパー、ファイルを未使用と指摘しているが、現在のforgeのPR一覧と差分、上位スタックの差分、またはPRコンテキストからスタック後続のPRで使われると確認できる場合。
- Do not skip when: 現在のPRがスタックの一部ではない、シンボルが公開APIである、または上位スタックでの利用を検証できない場合。
- Example signal: "Exported component is never used"に対して人が"used upstack"と返信している場合。

### 並行実装中の一時的な重複

- Confidence: candidate
- Skip when: 新しい経路を古い経路と並行して保ち、削除、置換、または検証を進める目的で、PRが少量のコードを意図的に重複させている場合。
- Do not skip when: 重複コードがセキュリティ、課金、データアクセス、API動作を変える場合、または長期的に共有抽象化を導入すればリスクが明確に下がる場合。
- Example signal: "Significant duplication"または"duplicated validation logic"に対し、担当者が旧経路の削除予定、または重複ロジックを意図的に局所化した理由を説明している場合。

### 既存のフレームワークやコンポーネントの不変条件で警告がカバーされる

- Confidence: candidate
- Skip when: 現在の差分または近くのコードで確認できる共有コンポーネント、フレームワーク契約、型の不変条件、または単一情報源によって、懸念がすでに保証されている場合。
- Do not skip when: 不変条件が仮定にすぎず強制されていない、タイミングに依存する、または値が分岐し得る非同期・状態境界をまたぐ場合。
- Example signal: 共有popoverがviewportの境界を強制する場合の、内側のpopoverにmax-heightがないというコメント。またはローカルでチェックした値と渡す値が同じ情報源に由来する場合のnullable値に関するコメント。

### 担当者が明示したフォローアップまたは先送りした整理

- Confidence: candidate
- Skip when: PRの担当者が既知のフォローアップだと明示し、現在のPRで動作が悪化せず、高リスク領域のコメントでもない場合。
- Do not skip when: エージェントが担当者の入力なしで作業している、問題が中～高重大度のプロダクト動作に関わる、または先送りすると新しい回帰を含むPRをマージすることになる場合。
- Example signal: "I'll worry about that later"や"we'll delete this eventually"。

### 自ら撤回された、または誤検知だと明示されたルールコメント

- Confidence: recurring
- Skip when: コメント本文または後続のBugbot返信で、指摘が撤回済み、適合済み、または誤検知だと明示され、エージェントが該当ルールをローカルで検証できる場合。
- Do not skip when: 高リスクの問題について、人が説明なしに"false positive"と言っているだけの場合。
- Example signal: 本文でファイルがすでに準拠していると説明されるファイル名ルールのコメント。

## 原則として質問する

以前のPRで似たものが却下されていても、次のカテゴリを自動的にスキップしないでください:

- セキュリティ、プライバシー、認証、課金、データ保持、学習データ、権限境界に関する指摘。
- 高重大度の指摘。
- 移行、スキーマ、冪等性、並行性、システム横断の動作に関する指摘。
- 提案された修正が小さく、プロダクトの意図を変えずに明確にリスクを下げるコメント。

過去のデータでは、人がセキュリティやデータフローに関するコメントを却下する場合がありました。これらはチーム全体のスキップルールではなく、担当者が判断すべき事項として扱います。

## 最近のbabysitから得た候補知見

babysit中または後に、チームで役立ちそうだが成熟していない候補知見をここに追記します。複数のPRでパターンが確認されたら、上記の節へ昇格させます。

### ブラウザー標準動作の手動による再実装

- Confidence: candidate
- Skip when: ほとんどありません。差分でブラウザー標準動作を手動の同等機能に置き換える場合（標準stickyからJSで位置合わせしたclone、標準スクロール対象指定から転送wheel/touchイベント、描画順の遮蔽からmask/clip-pathなど）、そのコードに対するBugbotのロジックバグ指摘は一貫して正当でした。
- Do not skip when: イベント転送の不足（wheelのdeltaMode、touchパン、端でのスクロール連鎖、tap slop）、mask/clipのヒットテストのずれ、または該当コードのobserverとReact状態のタイミング競合に関する指摘。デフォルトでは修正します。
- Example signal: "masks do not affect hit-testing"、"overlay blocks wheel scroll"、"ignores deltaMode"、"runs in the IntersectionObserver callback before React applies state"。
- Source: sticky遮蔽に関するPR一件。Bugbotの実行は6回、指摘は約18件で、却下せずすべて修正しました。

### 契約テストのずれは低コストで検証できる。まずテストを実行する

- Confidence: candidate
- Skip when: 検証そのものは決して省略しません。コマンド一回分のコストです。PRにプロトコルやドキュメントの散文を固定する契約テスト（SKILL.mdに対する正規表現、文言のスナップショットなど）があり、Bugbotが「テストとドキュメントが一致しなくなった」（またはその逆）と指摘したら、分類する前にそのテストをPRのtipで実行します。失敗すれば指摘が実証され、成功すれば却下返信に具体的な反証を示せます。
- Do not skip when: n/a。このパターンは却下ではなく、検証を簡単にする方法です。繰り返し実行後に軽い指摘を却下する経験則はここで誤ります。文言を固定するテストは、修正ラウンドで散文を編集するからこそずれることがあります。
- Example signal: 固定文の内容を先行する修正コミットで言い換えたPRに対し、"Contract test omits the pre-fix wait"と指摘され、tipでテストしたところ、引用されたアサーション自体が失敗した場合。
- Source: 文言を固定するPR一件。Bugbotの実行は8回で、7回目に先行する各指摘を修正して解決していたにもかかわらず、指摘は実際の問題でした。

### 同じPR内の後続修正ですでに直された古いセキュリティレビュー指摘

- Confidence: candidate
- Skip when: エージェントによるセキュリティレビュー（または類似レビュー）が認可やバリデーション呼び出しの不足を指摘し、通常はレビュー実行後の追加強化コミットによって、現在のPRのtipに同じゲートがテスト付きで明確に追加されている場合。
- Do not skip when: 指摘されたヘルパーが対象のprincipalに対して何もしない、保護対象の副作用の後にチェックを実行している、または指摘対象のprincipalのテストがない場合。
- Example signal: tipで副作用の前に同じガードを呼び出しているにもかかわらず、重大度HIGHの"missing authorization check"指摘がある場合。
- Source: セキュリティ強化コミットがレビュー実行より後だったwebhook endpointのPR一件。

### 意図的に狭いエラー条件を広げると、真のエラーを隠す

- Confidence: candidate
- Skip when: 特定の`errno`、エラーコード、ステータスクラスに絞った条件をcatch-allに広げるよう指摘され、その狭さに実質的な区別がある場合。典型例は`ENOENT`を条件にした依存関係のフォールバックです。"binary is not installed"という状況と"the command ran and failed"という状況は異なります。ゼロ以外の終了コードすべてで再試行すると、正当な失敗（見つからない、認証期限切れ、ネットワーク）もフォールバックで再実行し、そのフォールバックのエラーを報告して、本当のエラーを隠すことになります。
- Do not skip when: 同じカテゴリの別のケース（`EACCES`など、別の「バイナリを使えない」errnoや別のトランスポートレベル障害）を狭い条件が見落とす、未処理経路でデータを失うか部分状態を残す、または再試行が冪等で元のエラーも表面化する場合。
- Example signal: フォールバックが失敗操作ではなく依存関係の不足時に使われるコードに対して、"only retries when X fails with ENOENT … never tries the fallback even when a working Y exists"と指摘している場合。
- Source: コマンド名変更を行ったCLIのPR一件。フォールバックはコマンドの失敗ではなく、バイナリがない場合に備えたものでした。
