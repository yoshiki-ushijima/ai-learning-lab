# ノートを検索する

検索では、ユーザーがタイトルまたは本文のテキストからノートを見つけ、一致したノートを確認し、一致なしの状態と検索できない状態を区別できる。

## サブ機能

- `search-open` は、対応する各ブラウザー入口から検索を開く。
- `search-match` は、ノートデータを変更せず、タイトルと本文の一致を返す。
- `search-open-result` は、検索結果をノートエディターで開く。
- `search-empty` は、一致するものがないクエリに完全な空状態を表示する。
- `search-clear` はクエリを削除し、最近のノート表示に戻す。
- `search-cli` はターミナルから同じ一致ノートを返す。

## 到達方法（ユーザー視点）

- ブラウザーのツールバーで `Search` ボタンを選ぶ。
- 編集可能なフィールドの外側にフォーカスがある状態で、ブラウザー上で `/` を押す。
- ターミナルで `notes search <query>` を実行する。

## control-notes での操作

前提条件:

- Notes が `http://127.0.0.1:4173` で正常である。
- 使い捨てデータディレクトリに、本文が `Draft budget` の `Quarterly plan` が含まれる。
- `control-notes doctor` が想定した URL とデータディレクトリを報告する。

- **ツールバーから開く。** `Search` ボタンを選ぶ。`control-notes browser click --role button --name "Search"` を実行する。`Search notes` という名前のダイアログが表示され、その検索ボックスにフォーカスがある。
- **キーボードから開く。** ダイアログを閉じ、ページにフォーカスして `/` を押す。`control-notes browser press --key "/"` を実行する。同じダイアログが表示され、ページにスラッシュは挿入されない。
- **タイトルで一致。** `quarterly` と入力する。`control-notes browser fill --role searchbox --name "Search notes" --value "quarterly"` を実行する。`Search results` リストに `Quarterly plan` が含まれ、`Grocery list` は含まれない。
- **本文で一致。** クエリを `budget` に置き換える。`control-notes browser fill --role searchbox --name "Search notes" --value "budget"` を実行する。本文一致の抜粋とともに `Quarterly plan` が表示され続ける。
- **結果を開く。** `Quarterly plan` を選ぶ。`control-notes browser click --role link --name "Quarterly plan"` を実行する。ダイアログが閉じ、エディターの見出しが `Quarterly plan` になる。
- **空状態。** 検索を再度開き、`volcano` と入力する。`control-notes browser fill --role searchbox --name "Search notes" --value "volcano"` を実行する。検索完了後、`No matching notes` という名前のステータスが表示される。
- **クエリをクリアする。** `Clear search` を選ぶ。`control-notes browser click --role button --name "Clear search"` を実行する。検索ボックスが空になり、結果リストの代わりに `Recent notes` 領域が表示される。
- **CLI で一致。** ターミナルから検索する。`control-notes cli -- notes search "quarterly" --format json` を実行する。終了コード `0` で、stdout にタイトルが `Quarterly plan` のオブジェクトが1つ含まれる。
- **CLI で不一致。** 存在しない値を検索する。`control-notes cli -- notes search "volcano" --format json` を実行する。終了コード `0` で、stdout は `[]` となる。
- **証明。** 結果が表示された状態を取得する。`control-notes browser snapshot --aria --path artifacts/search/results.aria.txt` と `control-notes browser screenshot --path artifacts/search/results.png` を実行する。両方のアーティファクトに Notes、クエリ、`Quarterly plan` が示される。

## 注意点

- エディターまたは検索ボックスにフォーカスがあるときに `/` を押すと、検索を開かず文字が入力される。
- 結果の更新には短いデバウンスがある。一定時間待つのではなく、結果リストまたは空ステータスが表示されるまで待つ。
- ユーザーが `Include archived` を有効にしない限り、アーカイブ済みノートは除外される。
- CLI はデフォルトで人間向けの出力を使う。安定したアサーションには `--format json` を使う。
- 検索結果を開くとブラウザーの状態が変わる。別のクエリを検証する前に検索を再度開く。
