# ログイン 形式モデル検査

状態: 実施済み（2026-12-04）。対象はログイン入力検査の境界・順序と、セッション期限・延長条件の契約だけです。DB、BCrypt、HTTP、同時実行、画面、UTF-8バイト長の上限は対象外です。

## 目的と対応

宣言仕様（基本設計・詳細設計・確認ケース）と実装仕様（Java）を別々にZ3の式へ写像し、契約の不一致と境界の反例を探索します。57件の検査は、次の3つの契約に対する有限の検査であり、製品全体の正しさの証明ではありません。

| 対象 | 宣言仕様 | 実装仕様 | 検査した性質 |
| --- | --- | --- | --- |
| 入力検査 | C-102、IO-102、C-113 | `LoginService.validate` | 必須→長さ→文字種の順序、80・72の境界、禁止コードポイント、エラー優先順位 |
| セッション期限 | C-109、IO-105 | `SessionActivityPolicy.isExpired` | 30分ちょうどの期限切れ、29分59.999秒の有効、単調性、最終アクセス前の扱い |
| セッション延長 | C-109、IO-105 | `SessionActivityPolicy.extendsSession`、`SessionExpiryFilter` | 認証済み・成功・業務APIだけ延長する。認証API、失敗応答、未認証は延長しない |

## モデル構成

| ファイル | 役割 |
| --- | --- |
| `formal/login/domain.py` | 共通の定数・文字種regex・空判定 |
| `formal/login/spec_model.py` | 宣言仕様だけから作ったモデル |
| `formal/login/impl_model.py` | Javaの分岐を写した実装モデル |
| `formal/login/checks.py` | Z3検査、SAT/UNSAT/UNKNOWNの分類、証跡JSONの生成 |
| `formal/login/test_checks.py` | 形式検査ツール自体の単体テスト |
| `formal/test_workflow.py` | CIワークフローの構文と形式検証jobの実行入口の検査 |

宣言モデルと実装モデルは別ファイル・別式です。文字種regexの語彙は共有しますが、判定順序と式はそれぞれ独立に記述しています。

## 実行方法

リポジトリルートから実行します。

```powershell
pwsh -File ./scripts/setup-formal-verification.ps1
pwsh -File ./scripts/verify-formal.ps1

# 形式検査ツール自体のテスト
./.venv-formal/Scripts/python.exe -m unittest formal.login.test_checks formal.test_workflow -v
```

- Python 3.12.10、`z3-solver==5.0.0.0`（Z3 5.0.0）、`PyYAML==6.0.3`（CI定義検査用）。依存は`requirements-formal.txt`で固定。
- `setup-formal-verification.ps1`は`.venv-formal/`を作り、固定依存をインストールしてZ3のバージョンを確認します。
- `verify-formal.ps1`はZ3のバージョンを再確認してから検査を実行し、証跡JSONを更新します。
- CIでは`.github/workflows/quality-harness.yml`の`formal-verification` jobが同じコマンドを実行します。

## 今回の実行結果

2026-12-04に実行し、57件すべてが期待結果と一致しました。

```text
formal verification: 57/57 passed, unsat=12, sat=45, unknown=0
```

| 分類 | 件数 | 意味 |
| --- | --- | --- |
| `unsat` | 12 | 反例なし。契約違反・境界違反の反例が存在しない |
| `sat` | 45 | 境界の witness、または負のコントロールの反例が存在する |
| `unknown` | 0 | ソルバーが判定を返さなかった検査はない |

主な`unsat`検査は、入力検査の宣言モデルと実装モデルの一致、有効入力の受理、無効入力の拒否、期限の単調性、30分未満／以上の期限判定、延長条件の一致です。主な`sat`検査は、80／72受理、81／73拒否、空・null・禁止文字、30分ちょうどの期限切れ、399と400の境界、`/api/auth/`除外と`/api/authx`の扱いです。

負のコントロールは5件あり、いずれも`sat`でした。上限79、禁止文字検査の除去、期限を「30分超」にする変異、認証API除外の除去、400延長の変異を、検査が検出できたことを示します。これは製品の欠陥ではなく、検査自体の感度の確認です。

証跡: `docs/設計書/テスト設計/ログイン/形式モデル検査/formal-verification.json`。証跡には実行日時、Z3とPythonのバージョン、git commitとdirty状態、宣言・実装・モデルのSHA-256、前提、境界、全57件の期待結果・実結果・witness／反例を含めています。

## 前提と境界

- 入力はUnicodeスカラー値の列として扱い、JavaのUTF-16コード単位や不正サロゲートの例外はモデル化していません。
- 入力長はコードポイント数、時刻はミリ秒整数で扱います。30分＝1800000ミリ秒です。
- セッション期限の検査は、認証済みセッションが存在する場合だけを対象にしています。
- HTTPステータスは100〜599の範囲だけを検査します。
- 文字種regexは基本設計の範囲を写した抽象です。Javaの`String.matches`との差はJUnitの具体例で確認します。
- BCrypt、DB、HTTP経路解決、セッションID再生成、同時要求、画面表示はモデル外です。

## 前回記録との関係

以前のREADMEには2026-11-27の16件すべて`unsat`という記録がありました。これは当時の別モデルに対する結果で、現在の57件の証跡ではありません。現在の証跡は上記の`formal-verification.json`だけを正本とし、古い16件の数値を現在の検査結果として再利用しません。

## 未検証範囲

DBアクセス、BCryptの照合結果、セッションCookie属性、CSRF、HTTPステータス変換、画面の表示・操作、同時ログイン（Q-012）、セッションID再生成、UTF-8バイト長による拒否はこのモデルに含めません。これらはJUnit、APIテスト、DBテスト、Playwrightで確認します。
