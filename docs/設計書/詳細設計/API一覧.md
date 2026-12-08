# API一覧

S-001 ログインで利用するAPIの正本。共通のエラー形式とログ方針は[例外処理・ログ方式](例外処理・ログ方式.md)に従う。状態: 実装・検証中（2026-11-26）。

## 共通

- 要求・応答は `application/json;charset=UTF-8`。日時はISO-8601、タイムゾーンはUTC。
- エラーは `{code, message, details, field?}`。`message` は利用者向けの固定文言で、入力値・例外本文を含めない。
- パスワード、Cookie、セッショントークンは応答・通常ログへ出さない。
- 認証済みの変更APIは `X-XSRF-TOKEN` ヘッダを必須とする（[認証・セッション方式](認証・セッション方式.md)）。

## POST /api/auth/login

| 項目 | 内容 |
| --- | --- |
| 認証 | 不要。CSRF検証の対象外 |
| 要求 | `{"loginId":"...","password":"..."}`。両方とも文字列。未知項目・数値等の暗黙変換は400 |
| 成功 | 200 `{"userId":"U0001","userRole":"EMPLOYEE","userName":"山田 太郎"}`。新しいセッションとCSRFトークンを確立する |
| 入力違反 | 400。`LOGIN_ID_REQUIRED`、`LOGIN_ID_TOO_LONG`、`LOGIN_ID_INVALID_CHARACTERS`、`PASSWORD_REQUIRED`、`PASSWORD_TOO_LONG`、`PASSWORD_INVALID_CHARACTERS`。`field` は `loginId` または `password` |
| 資格情報不一致 | 401 `INVALID_CREDENTIALS`「ログインIDまたはパスワードが正しくありません。」 |
| 要求形式不正 | 400 `VALIDATION_ERROR` |
| 内部障害 | 500 `INTERNAL_ERROR`（DB障害・ロール不正を含む） |

入力値は変換しない。ログインIDは1〜80コードポイントの `[A-Za-z0-9._-]`、パスワードは1〜72コードポイントで制御文字を含まず、UTF-8で72バイト以内。72バイト超は照合せず401。

## GET /api/auth/me

| 項目 | 内容 |
| --- | --- |
| 認証 | 必要 |
| 成功 | 200 `{"userId","userRole","userName"}`。要求のたびにDBから最新の利用者を取得する |
| 未認証 | 401 `UNAUTHENTICATED`「ログインしてください。」 |
| 期限切れ | 401 `SESSION_EXPIRED`「セッションの有効期限が切れました。再度ログインしてください。」 |
| DB障害 | 500 `INTERNAL_ERROR` |

認証状態確認はセッションの最終業務アクセス時刻を延長しない。

## GET /api/auth/csrf

| 項目 | 内容 |
| --- | --- |
| 認証 | 不要 |
| 成功 | 200 `{"token":"..."}`。`XSRF-TOKEN` Cookieも更新する |
| 期限延長 | しない |

## POST /api/auth/logout

| 項目 | 内容 |
| --- | --- |
| 認証 | 必要。`X-XSRF-TOKEN` 必須 |
| 成功 | 204。セッション・CSRFトークン・Cookieを破棄する |
| CSRF不一致 | 403 `FORBIDDEN` |
| 未認証 | 401 `UNAUTHENTICATED` |

## 固定コード

| code | HTTP | 用途 |
| --- | --- | --- |
| `LOGIN_ID_REQUIRED` / `PASSWORD_REQUIRED` | 400 | 必須違反 |
| `LOGIN_ID_TOO_LONG` / `PASSWORD_TOO_LONG` | 400 | 長さ違反 |
| `LOGIN_ID_INVALID_CHARACTERS` / `PASSWORD_INVALID_CHARACTERS` | 400 | 文字種違反 |
| `VALIDATION_ERROR` | 400 | JSON形式・未知項目・型違反 |
| `INVALID_CREDENTIALS` | 401 | 資格情報不一致 |
| `UNAUTHENTICATED` | 401 | 未認証 |
| `SESSION_EXPIRED` | 401 | 期限切れ |
| `FORBIDDEN` | 403 | CSRF不一致・権限不足 |
| `INTERNAL_ERROR` | 500 | 内部障害 |
