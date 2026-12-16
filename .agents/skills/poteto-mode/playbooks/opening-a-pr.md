<!-- markdownlint-disable MD041 -->

### PRを開く

ほかの各プレイブックの最後に呼び出されます。

trunkをベースにしたgitワークツリーで作業し、無関係な作業を含めないでください。リベースして、マージ可能な小さなコミットにまとめます。コミット前に`cursor-team-kit`の`/deslop`を差分に対して実行します。

タイトル: `type(scope): subject`。変更の要となる実在のシンボルがあれば、その名前を付けます。本文: 1分で読める最大40行の説明とし、次の`##`見出しを順に含め、空の見出しは省略します: `## Why`, `## What changed`, `## Scope`, `## Tradeoffs`（レビュー担当が聞きそうな、却下した代替案のみ）, `## Blast Radius`, `## Verification`。

後続PRはベースブランチを使って積み重ねます。実行で使うPRツールを通して、レビュー可能な状態（`draft: false`）で開きます。そのようなツールがなければ、`--draft`なしの`gh pr create`を使います。OriginのCLIでリポジトリを解決できる場合は`origin pr create --status open`を使います。PRを開いてもbabysitは開始しません。
