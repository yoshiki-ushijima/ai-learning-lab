"""Shared vocabulary for the login formal models.

The two models are kept in separate modules. This module only defines the
declared constants, result codes, and character classes that both sides
observe. It does not calculate either result.
"""

from z3 import And, Bool, Concat, Int, Length, Not, Or, Plus, Re, Range, Star, String, Union

LOGIN_ID_REQUIRED = 1
LOGIN_ID_TOO_LONG = 2
LOGIN_ID_INVALID_CHARACTERS = 3
PASSWORD_REQUIRED = 4
PASSWORD_TOO_LONG = 5
PASSWORD_INVALID_CHARACTERS = 6
ACCEPT = 0

LOGIN_ID_MAX_CODEPOINTS = 80
PASSWORD_MAX_CODEPOINTS = 72
PASSWORD_MAX_UTF8_BYTES = 72
TIMEOUT_MILLISECONDS = 30 * 60 * 1000

HTTP_STATUS_MIN = 100
HTTP_STATUS_MAX = 599

BUSINESS_API_PREFIX = "/api/"
AUTH_API_PREFIX = "/api/auth/"

# 基本設計の許可文字: 半角英字、半角数字、ハイフン、アンダースコア、ピリオド。
LOGIN_ID_ALLOWED_RE = Plus(
    Union(
        Range("A", "Z"),
        Range("a", "z"),
        Range("0", "9"),
        Re("-"),
        Re("_"),
        Re("."),
    )
)

# 詳細設計が禁止するコードポイント。JavaのisForbiddenPasswordCharacterと同じ範囲。
PASSWORD_FORBIDDEN_RE = Union(
    Range("\u0000", "\u001f"),
    Range("\u007f", "\u009f"),
    Re("\u2028"),
    Re("\u2029"),
)

# Unicodeのスカラー値の範囲。サロゲートはUnicode文字列として前提にしない。
ANY_SCALAR_RE = Union(Range("\u0000", "\ud7ff"), Range("\ue000", "\U0010ffff"))
PASSWORD_CONTAINS_FORBIDDEN_RE = Concat(
    Star(ANY_SCALAR_RE), PASSWORD_FORBIDDEN_RE, Star(ANY_SCALAR_RE)
)


def is_blank(is_null, value):
    """必須検査の未指定・null・空文字を、実装と同じ観測へ写す。"""
    return Or(is_null, Length(value) == 0)


def blank_observation(is_null, value):
    """名前付き観測点。検査式の読み手が必須判定を追えるようにする。"""
    return is_blank(is_null, value)

