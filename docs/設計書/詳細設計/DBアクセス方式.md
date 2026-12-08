# DBアクセス方式

## 目的と適用範囲

SQLの配置、共通実行部品の利用、取得件数と例外の扱いを統一する。本方式は現在の `ai-learning-lab` に移植した `DataAccess` とそのテストを対象とする。DBへの業務アクセスを行うRepository・Serviceは未実装である。

## 呼び出し経路

```text
Controller → Service → 機能別Repository → DataAccess → JdbcTemplate → PostgreSQL
```

- SQL、バインド値、`RowMapper`による行変換は機能別Repositoryに置く。
- `DataAccess` は `shared.infrastructure.persistence` に配置し、SQL実行と取得件数・更新件数の共通契約を担う。
- Controller / ServiceからDataAccessを直接呼ばない。業務トランザクションはServiceが管理する。
- 入力値をSQL文字列へ連結せず、プレースホルダーへバインドする。
- DB・SQLの失敗を空リストや成功値へ置き換えず、Spring JDBCの例外を伝播する。

## 共通インターフェース

| メソッド | 契約 |
| --- | --- |
| `selectList(sql, mapper, parameters...)` | 型付き一覧。0件は空リスト、SQLの順序を保つ。 |
| `selectOne(sql, mapper, parameters...)` | 0件は`Optional.empty()`、1件は値、複数件は`IncorrectResultSizeDataAccessException`。mapperのnull返却は拒否する。 |
| `selectMaps(sql, parameters...)` | 列名・別名をキーにした一覧。0件は空リスト、SQL NULLはnullのまま保持。 |
| `selectValue(sql, type, parameters...)` | 1行1列の値。SQL NULLはnull、0件・複数件はSpringの件数例外。 |
| `executeUpdate(sql, parameters...)` | INSERT / UPDATE / DELETEの影響行数を返す。0件もそのまま返す。 |

SQLで必要な `ORDER BY` を定義する。取得0件や影響行数の業務判断は呼び出し元のServiceが行う。Repository・共通部品は独自のコミット、ロールバック、リトライを行わない。

## テストと実行

- `DataAccessTest` は一覧順序・0/1/複数件・NULL・プレースホルダー・更新件数・SQL例外の伝播をPostgreSQLで確認する。
- DBテストは `@EnabledIfSystemProperty(run.db.tests=true)` により通常のJUnit実行ではスキップし、既存の専用一時クラスタから実行する。
- リポジトリルートから `./scripts/test-db-access.ps1` を実行する。同スクリプトはDataAccessTestを使い捨てPostgreSQLで実行し、既存の開発DBには接続しない。
- テスト時は `DataAccess` を通る本番SQLを検査し、テストデータの準備・結果確認のJdbcTemplate利用は許容する。
