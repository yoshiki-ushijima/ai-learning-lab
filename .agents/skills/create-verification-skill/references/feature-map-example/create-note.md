# ノートを作成する

ノート作成では、ユーザーがブラウザーまたは CLI からタイトル付きのノートを保存し、未完了の下書きをキャンセルして、保存済みノートをユーザー向けの別画面で確認できる。

## サブ機能

- `create-open` は各ブラウザー入口から空のエディターを開く。
- `create-save` はタイトルと本文を永続化する。
- `create-cancel` は未完了のブラウザー下書きを破棄する。
- `create-cli` はターミナルから同じ形式のノートを作成する。

## 到達方法（ユーザー視点）

- ブラウザーのツールバーで `New note` ボタンを選ぶ。
- 編集可能なフィールドの外側にフォーカスがある状態で、ブラウザー上で `n` を押す。
- ターミナルで `notes create --title <title> --body <body>` を実行する。

## control-notes での操作

前提条件:

- Notes が `http://127.0.0.1:4173` で正常である。
- `Release checklist` というタイトルのノートがない。
- `control-notes doctor` が想定した URL と使い捨てデータディレクトリを報告する。

- **エディターを開く。** `New note` を選ぶ。`control-notes browser click --role button --name "New note"` を実行する。`Note editor` という名前のフォームが表示され、`Title` テキストボックスにフォーカスがある。
- **内容を入力する。** タイトルと本文を入力する。`control-notes browser fill --role textbox --name "Title" --value "Release checklist"` と `control-notes browser fill --role textbox --name "Body" --value "Tag and publish"` を実行する。`Save note` ボタンが有効になる。
- **ノートを保存する。** `Save note` を選ぶ。`control-notes browser click --role button --name "Save note"` を実行する。`Note saved` という名前のステータスが表示され、見出しは `Release checklist` になる。
- **永続化を確認する。** ノート一覧に戻り、ノートを再度開く。`control-notes browser click --role link --name "All notes"` と `control-notes browser click --role link --name "Release checklist"` を実行する。エディターに保存された両方の値が表示される。
- **下書きをキャンセルする。** 新しいノートを開き、`Discard me` と入力して `Cancel` を選ぶ。`control-notes browser click --role button --name "New note"`、`control-notes browser fill --role textbox --name "Title" --value "Discard me"`、`control-notes browser click --role button --name "Cancel"` を実行する。ノート一覧に戻り、`Discard me` のリンクがない。
- **CLI の入口。** 2つ目のノートを作成する。`control-notes cli -- notes create --title "CLI note" --body "Created from terminal" --format json` を実行する。終了コード `0` で、stdout に新しいノート ID とタイトルが含まれる。
- **証明。** 保存した両方のノートを `All notes` から再度開く。`control-notes browser snapshot --aria --path artifacts/create-note/list.aria.txt` と `control-notes browser screenshot --path artifacts/create-note/list.png` を実行する。アーティファクトに `Release checklist` と `CLI note` が表示される。

## 注意点

- テキストボックスにフォーカスがある状態で `n` を押すと、新しいエディターを開かず、その文字が入力される。
- 保存時にタイトルの前後の空白は削除される。下書きの入力値ではなく、表示されたタイトルを検証する。
- 保存ステータスだけでは十分な証明にならない。一覧からノートを再度開く。
- フィクスチャのクリーンアップ時に `Release checklist` と `CLI note` を削除するが、証明アーティファクトは保持する。
