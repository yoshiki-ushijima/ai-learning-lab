<!-- markdownlint-disable MD041 -->

### ワークツリーとシミュレーターのクリーンアップ

1. スナップショットを取り、監査します。`df -h /`の結果を記録してから、`scripts/worktree-audit.sh [-b <pr-base-ref>] [repo-path]`（principle-build-the-lever）を実行します。`-b`を指定しない場合、`MERGED`を`origin/HEAD`と照合するため、PRが別ブランチを対象にしている場合は`-b origin/<branch>`を渡します。スクリプトは手入力のパスではなく`git worktree list`から取得したパスを読みます。手入力した`myrepo-worktrees/x`では、`.cursor/worktrees/myrepo/x`にあるワークツリーを見落とすためです（principle-encode-lessons-in-structure）。サイズ、経過時間、マージ状態、未コミット作業、PR状態、最後に触れたチャットを使って各ワークツリーを分類し、整理先の候補を示します。トランスクリプトの走査には時間がかかるため、バックグラウンドで実行します。
2. 整理先の分類は助言であり、許可ではありません。固定されたチャットと現在進行中のチャットこそが実際の情報源です（principle-prove-it-works）。それらの一覧をユーザーまたはサイドバーから取得し、候補を一つずつ照合します。leverageツールが、ユーザーに固定されていたワークツリーを`safe`と誤分類したため、固定状態の一覧を優先します。
3. 削除前に利用状況を確認します。`verify-recent-chat`の各行と、判断に迷う項目については、サブエージェントを割り当ててトランスクリプトを読み、そのチャットが固定または進行中か、どのワークツリーを使っているか報告させます（トランスクリプトは大量データなのでprinciple-guard-the-context-windowを適用）。固定チャットがバックグラウンドのサブエージェント経由でarena用と再現用のツリーを兄弟ワークツリーに作る場合、それらはサイドバーに名前が表示されなくても利用中です。Subagentsの節に従い、各サブエージェントの推論レベルを作業に合わせて選びます。
4. 不可逆な損失が起こる場合は一時停止します。`wip:N`は追跡対象の未コミット編集がN件あることを示します。クリーンなワークツリーの削除ならブランチから復元できますが、未コミット作業は失われるため、差分を見せて判断を得ます。`scratch:N`は追跡対象外の使い捨てファイルを示します。削除して構いませんが、ファイル名を伝えます。Autonomyに従い、クリーンでマージ済み、かつ未使用の項目は続行します。`wip`と使用中の項目は一時停止します。
5. 確認済みの対象を整理します。各パスに対して`git worktree remove --force <path>`を実行します。gitignore対象のビルド成果物が原因でディレクトリが残る場合は`rm -rf`で削除し、その後`git worktree prune`を実行します。ブランチ参照は残るため、コミットは失われません。`df -h /`を再確認し、一覧を再表示します。
6. シミュレーターなどの容量回収。通常、次に大きな効果があるのはシミュレーターです。`xcrun simctl --set testing delete all`（XCTestDevicesのクローン）、`xcrun simctl delete unavailable`、`xcrun simctl runtime list`を実行し、古いruntimeは`runtime delete <id>`で削除します。必要なら、Xcodeの`DerivedData`と`iOS DeviceSupport`、`~/Library/Application Support/Cursor`（`state.vscdb.backup`、およびワークスペースとして開いたフォルダー名を持つ`<root>`が肥大化した場合の`snapshots/roots/<root>`）、パッケージキャッシュ（pnpm、uv、brew、yarn）も対象にします。ユーザーが残すよう指定していないキャッシュだけを消去します。

このプレイブックは、コードレビューで誤操作を検出する仕組みなしにユーザー状態を削除する唯一のものです。そのため、上記のゲートがレビューに相当します。

**返信:** `df -h /`の変更前後と回収容量、削除したワークツリー、保留した各項目の理由を一行で示します（どのチャットが使用中か、または未コミット作業があるか）。
