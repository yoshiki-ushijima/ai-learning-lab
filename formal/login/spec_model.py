"""Declared login contracts, transcribed from the design documents only.

Sources:
- docs/設計書/詳細設計/ログイン/index.html#C-102, #IO-102
- docs/設計書/基本設計/ログイン/基本設計.html#input-0, #input-characters
- docs/設計書/詳細設計/ログイン/index.html#C-109, #IO-105
- docs/設計書/テスト設計/ログイン/cases.json (LOGIN-TC-001..032)

The declared model is deliberately not written by calling the implementation
model. Shared character classes are vocabulary, not shared result logic.
"""

from z3 import And, If, InRe, Length, Not, PrefixOf

from formal.login.domain import (
    ACCEPT,
    AUTH_API_PREFIX,
    BUSINESS_API_PREFIX,
    LOGIN_ID_INVALID_CHARACTERS,
    LOGIN_ID_MAX_CODEPOINTS,
    LOGIN_ID_REQUIRED,
    LOGIN_ID_ALLOWED_RE,
    LOGIN_ID_TOO_LONG,
    PASSWORD_CONTAINS_FORBIDDEN_RE,
    PASSWORD_INVALID_CHARACTERS,
    PASSWORD_MAX_CODEPOINTS,
    PASSWORD_REQUIRED,
    PASSWORD_TOO_LONG,
    blank_observation,
)


def login_validation_result(
    login_is_null, login_id, password_is_null, password
):
    """C-102/IO-102の規則を、必須→長さ→文字種の宣言順で表す。"""
    login_required = blank_observation(login_is_null, login_id)
    login_too_long = And(
        Not(login_required), Length(login_id) > LOGIN_ID_MAX_CODEPOINTS
    )
    login_invalid = And(
        Not(login_required),
        Not(login_too_long),
        Not(InRe(login_id, LOGIN_ID_ALLOWED_RE)),
    )

    password_required = blank_observation(password_is_null, password)
    password_too_long = And(
        Not(password_required), Length(password) > PASSWORD_MAX_CODEPOINTS
    )
    password_invalid = And(
        Not(password_required),
        Not(password_too_long),
        InRe(password, PASSWORD_CONTAINS_FORBIDDEN_RE),
    )

    return If(
        login_required,
        LOGIN_ID_REQUIRED,
        If(
            login_too_long,
            LOGIN_ID_TOO_LONG,
            If(
                login_invalid,
                LOGIN_ID_INVALID_CHARACTERS,
                If(
                    password_required,
                    PASSWORD_REQUIRED,
                    If(
                        password_too_long,
                        PASSWORD_TOO_LONG,
                        If(
                            password_invalid,
                            PASSWORD_INVALID_CHARACTERS,
                            ACCEPT,
                        ),
                    ),
                ),
            ),
        ),
    )


def session_expired(elapsed_ms):
    """C-109/IO-105: 最終業務アクセスから30分以上を期限切れとする。"""
    return elapsed_ms >= 30 * 60 * 1000


def extends_session(authenticated, path, status):
    """C-109/IO-105: 認証済み・成功・業務APIだけが延長する。"""
    return And(
        authenticated,
        status < 400,
        PrefixOf(BUSINESS_API_PREFIX, path),
        Not(PrefixOf(AUTH_API_PREFIX, path)),
    )

