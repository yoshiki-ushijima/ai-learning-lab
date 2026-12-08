"""Execute the login formal checks and write machine-readable evidence.

The checks compare the declared model with the implementation model, then
check boundary witnesses and deliberate mutants. A mutant returning sat is a
negative control: it shows the checker can detect a defect in the modeled
contract. It is not a product failure.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import platform
import subprocess
from datetime import datetime
from importlib import metadata
from pathlib import Path
from typing import Any

import z3

from formal.login import impl_model, spec_model
from formal.login.domain import (
    ACCEPT,
    AUTH_API_PREFIX,
    BUSINESS_API_PREFIX,
    HTTP_STATUS_MAX,
    HTTP_STATUS_MIN,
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
    TIMEOUT_MILLISECONDS,
    is_blank,
)

ROOT = Path(__file__).resolve().parents[2]
DEFAULT_EVIDENCE = (
    ROOT
    / "docs"
    / "設計書"
    / "テスト設計"
    / "ログイン"
    / "形式モデル検査"
    / "formal-verification.json"
)
SOLVER_TIMEOUT_MS = 30_000

SOURCE_GROUPS = {
    "declared": [
        "docs/設計書/基本設計/ログイン/基本設計.html",
        "docs/設計書/詳細設計/ログイン/index.html",
        "docs/設計書/テスト設計/ログイン/cases.json",
    ],
    "implementation": [
        "backend/src/main/java/com/example/ailearninglab/auth/application/LoginService.java",
        "backend/src/main/java/com/example/ailearninglab/auth/application/SessionActivityPolicy.java",
        "backend/src/main/java/com/example/ailearninglab/auth/infrastructure/SessionExpiryFilter.java",
    ],
    "models": [
        "formal/login/domain.py",
        "formal/login/spec_model.py",
        "formal/login/impl_model.py",
        "formal/login/checks.py",
    ],
}

LOGIN_IS_NULL = z3.Bool("login_is_null")
LOGIN_ID = z3.String("login_id")
PASSWORD_IS_NULL = z3.Bool("password_is_null")
PASSWORD = z3.String("password")

IMPL_VALIDATION = impl_model.login_validation_result(
    LOGIN_IS_NULL, LOGIN_ID, PASSWORD_IS_NULL, PASSWORD
)
SPEC_VALIDATION = spec_model.login_validation_result(
    LOGIN_IS_NULL, LOGIN_ID, PASSWORD_IS_NULL, PASSWORD
)
LOGIN_VALID = z3.And(
    z3.Not(is_blank(LOGIN_IS_NULL, LOGIN_ID)),
    z3.Length(LOGIN_ID) <= LOGIN_ID_MAX_CODEPOINTS,
    z3.InRe(LOGIN_ID, LOGIN_ID_ALLOWED_RE),
)
PASSWORD_VALID = z3.And(
    z3.Not(is_blank(PASSWORD_IS_NULL, PASSWORD)),
    z3.Length(PASSWORD) <= PASSWORD_MAX_CODEPOINTS,
    z3.Not(z3.InRe(PASSWORD, PASSWORD_CONTAINS_FORBIDDEN_RE)),
)
VALID_INPUT = z3.And(LOGIN_VALID, PASSWORD_VALID)

LAST_MS = z3.Int("last_business_access_ms")
NOW_MS = z3.Int("now_ms")
ELAPSED_MS = z3.Int("elapsed_ms")
DELTA_MS = z3.Int("delta_ms")
IMPL_EXPIRED = impl_model.session_expired(LAST_MS, NOW_MS)
SPEC_EXPIRED = spec_model.session_expired(ELAPSED_MS)
ELAPSED_RELATION = ELAPSED_MS == NOW_MS - LAST_MS

AUTHENTICATED = z3.Bool("authenticated")
PATH = z3.String("path")
STATUS = z3.Int("status")
IMPL_EXTENDS = impl_model.should_extend_session(AUTHENTICATED, PATH, STATUS)
SPEC_EXTENDS = spec_model.extends_session(AUTHENTICATED, PATH, STATUS)
STATUS_RANGE = z3.And(STATUS >= HTTP_STATUS_MIN, STATUS <= HTTP_STATUS_MAX)


def _source_hashes():
    hashes = {}
    for group, paths in SOURCE_GROUPS.items():
        hashes[group] = []
        for relative in paths:
            data = (ROOT / relative).read_bytes()
            hashes[group].append(
                {"path": relative, "sha256": hashlib.sha256(data).hexdigest()}
            )
    return hashes


def _git_state():
    try:
        commit = subprocess.run(
            ["git", "rev-parse", "HEAD"],
            cwd=ROOT,
            check=True,
            capture_output=True,
            text=True,
        ).stdout.strip()
        dirty = bool(
            subprocess.run(
                ["git", "status", "--porcelain"],
                cwd=ROOT,
                check=True,
                capture_output=True,
                text=True,
            ).stdout.strip()
        )
        return {"commit": commit, "dirty": dirty}
    except (OSError, subprocess.CalledProcessError):
        return {"commit": None, "dirty": None}


def _case(login_value, password_value, *, login_null=False, password_null=False):
    return z3.And(
        LOGIN_IS_NULL == login_null,
        LOGIN_ID == z3.StringVal("" if login_null else login_value),
        PASSWORD_IS_NULL == password_null,
        PASSWORD == z3.StringVal("" if password_null else password_value),
    )


def _add(checks, *, check_id, kind, description, formula, expected, source):
    checks.append(
        {
            "id": check_id,
            "kind": kind,
            "description": description,
            "formula": formula,
            "expected": expected,
            "source": source,
        }
    )


def _run_one(check):
    solver = z3.Solver()
    solver.set(timeout=SOLVER_TIMEOUT_MS)
    solver.add(check["formula"])
    result = solver.check()
    if result == z3.sat:
        actual = "sat"
    elif result == z3.unsat:
        actual = "unsat"
    else:
        actual = "unknown"

    entry = {
        "id": check["id"],
        "kind": check["kind"],
        "description": check["description"],
        "source": check["source"],
        "expected": check["expected"],
        "actual": actual,
        "result": "passed" if actual == check["expected"] else "failed",
    }
    if result == z3.sat:
        model = str(solver.model())
        entry["model"] = model
        if check["expected"] == "unsat" or check["kind"] == "negative-control":
            entry["counterexample"] = model
    elif result == z3.unknown:
        entry["reasonUnknown"] = solver.reason_unknown()
    return entry


def _build_checks():
    checks = []
    validation_source = "C-102/IO-102; LoginService.validate"
    session_source = "C-109/IO-105; SessionActivityPolicy.isExpired"
    extension_source = (
        "C-109/IO-105; SessionActivityPolicy.extendsSession and "
        "SessionExpiryFilter.doFilterInternal"
    )

    _add(
        checks,
        check_id="validation_matches_declared_spec",
        kind="equivalence",
        description="入力検査の実装結果が、必須→長さ→文字種の宣言結果と常に一致する",
        formula=z3.Not(IMPL_VALIDATION == SPEC_VALIDATION),
        expected="unsat",
        source=validation_source,
    )
    _add(
        checks,
        check_id="validation_no_invalid_input_accepted",
        kind="safety",
        description="空・長さ超過・禁止文字を含む入力が受理されない",
        formula=z3.And(IMPL_VALIDATION == ACCEPT, z3.Not(VALID_INPUT)),
        expected="unsat",
        source=validation_source,
    )
    _add(
        checks,
        check_id="validation_every_valid_input_accepted",
        kind="completeness",
        description="宣言上の有効入力が入力検査で必ず受理される",
        formula=z3.And(VALID_INPUT, IMPL_VALIDATION != ACCEPT),
        expected="unsat",
        source=validation_source,
    )

    direct_cases = [
        (
            "validation_witness_accept_boundary_80_72",
            "80コードポイントのログインIDと72のパスワードが受理される",
            _case("a" * 80, "b" * 72),
            ACCEPT,
        ),
        (
            "validation_witness_login_required",
            "空のログインIDがLOGIN_ID_REQUIREDになる",
            _case("", "secret"),
            LOGIN_ID_REQUIRED,
        ),
        (
            "validation_witness_login_null",
            "nullのログインIDがLOGIN_ID_REQUIREDになる",
            _case("", "secret", login_null=True),
            LOGIN_ID_REQUIRED,
        ),
        (
            "validation_witness_login_81",
            "81コードポイントのログインIDがLOGIN_ID_TOO_LONGになる",
            _case("a" * 81, "secret"),
            LOGIN_ID_TOO_LONG,
        ),
        (
            "validation_witness_login_bad_char",
            "空白を含むログインIDがLOGIN_ID_INVALID_CHARACTERSになる",
            _case("user 01", "secret"),
            LOGIN_ID_INVALID_CHARACTERS,
        ),
        (
            "validation_witness_password_required",
            "空のパスワードがPASSWORD_REQUIREDになる",
            _case("employee001", ""),
            PASSWORD_REQUIRED,
        ),
        (
            "validation_witness_password_73",
            "73コードポイントのパスワードがPASSWORD_TOO_LONGになる",
            _case("employee001", "b" * 73),
            PASSWORD_TOO_LONG,
        ),
        (
            "validation_witness_password_control",
            "改行を含むパスワードがPASSWORD_INVALID_CHARACTERSになる",
            _case("employee001", "pass\nword"),
            PASSWORD_INVALID_CHARACTERS,
        ),
        (
            "validation_witness_login_error_precedes_password_error",
            "ログインID長さ違反とパスワード長さ違反が同時でもログインIDの違反を返す",
            _case("a" * 81, "b" * 73),
            LOGIN_ID_TOO_LONG,
        ),
        (
            "validation_witness_password_length_precedes_character_error",
            "パスワードの長さ違反が文字種違反より先に返る",
            _case("employee001", "b" * 73 + "\n"),
            PASSWORD_TOO_LONG,
        ),
        (
            "validation_witness_non_ascii_login_rejected",
            "全角英数字のログインIDが文字種違反になる",
            _case("ｕｓｅｒ０１", "secret"),
            LOGIN_ID_INVALID_CHARACTERS,
        ),
        (
            "validation_witness_spaces_preserved_in_password",
            "前後空白を含むパスワードが入力検査で受理される",
            _case("employee001", " secret "),
            ACCEPT,
        ),
    ]
    for check_id, description, case, expected_result in direct_cases:
        _add(
            checks,
            check_id=check_id,
            kind="witness",
            description=description,
            formula=z3.And(case, IMPL_VALIDATION == expected_result),
            expected="sat",
            source=validation_source,
        )

    class MappingCase:
        pass

    mapping_cases = []
    for index, value in enumerate(
        ["employee001", "user-01", "user_01", "user.01"], start=1
    ):
        mapping_cases.append(
            (
                f"validation_mapping_allowed_login_{index:02d}",
                f"基本設計のログインID許可例「{value}」が受理される",
                z3.And(_case(value, "secret"), IMPL_VALIDATION == ACCEPT),
            )
        )
    for index, value in enumerate(
        ["user 01", "ｕｓｅｒ０１", "user@example.com"], start=1
    ):
        mapping_cases.append(
            (
                f"validation_mapping_rejected_login_{index:02d}",
                f"基本設計のログインID禁止例「{value}」が文字種違反になる",
                z3.And(
                    _case(value, "secret"),
                    IMPL_VALIDATION == LOGIN_ID_INVALID_CHARACTERS,
                ),
            )
        )

    forbidden_codepoints = [
        0x0000,
        0x0009,
        0x000A,
        0x000D,
        0x001F,
        0x007F,
        0x0080,
        0x009F,
        0x2028,
        0x2029,
    ]
    for code in forbidden_codepoints:
        mapping_cases.append(
            (
                f"validation_mapping_forbidden_password_codepoint_{code:04X}",
                f"禁止コードポイントU+{code:04X}を含むパスワードが文字種違反になる",
                z3.And(
                    _case("employee001", "a" + chr(code) + "b"),
                    IMPL_VALIDATION == PASSWORD_INVALID_CHARACTERS,
                ),
            )
        )
    for index, value in enumerate(
        ["DailyReport123!", " secret ", "日報#123", chr(0x1F600)], start=1
    ):
        mapping_cases.append(
            (
                f"validation_mapping_allowed_password_{index:02d}",
                f"基本設計のパスワード許可例「{value}」が受理される",
                z3.And(_case("employee001", value), IMPL_VALIDATION == ACCEPT),
            )
        )
    for check_id, description, formula in mapping_cases:
        _add(
            checks,
            check_id=check_id,
            kind="mapping",
            description=description,
            formula=formula,
            expected="sat",
            source=validation_source,
        )

    _add(
        checks,
        check_id="session_expiry_matches_declared_spec",
        kind="equivalence",
        description="経過ミリ秒から求めた期限判定が、最終アクセスと現在時刻から求めた実装判定と一致する",
        formula=z3.Not(
            z3.Implies(ELAPSED_RELATION, IMPL_EXPIRED == SPEC_EXPIRED)
        ),
        expected="unsat",
        source=session_source,
    )
    _add(
        checks,
        check_id="session_expiry_is_monotonic",
        kind="property",
        description="期限切れは時間の経過で解除されない",
        formula=z3.And(
            ELAPSED_RELATION,
            IMPL_EXPIRED,
            DELTA_MS >= 0,
            z3.Not(impl_model.session_expired(LAST_MS, NOW_MS + DELTA_MS)),
        ),
        expected="unsat",
        source=session_source,
    )
    _add(
        checks,
        check_id="session_expiry_no_early_expiry",
        kind="safety",
        description="30分未満の経過時間で期限切れにならない",
        formula=z3.And(
            ELAPSED_RELATION,
            ELAPSED_MS >= 0,
            ELAPSED_MS < TIMEOUT_MILLISECONDS,
            IMPL_EXPIRED,
        ),
        expected="unsat",
        source=session_source,
    )
    _add(
        checks,
        check_id="session_expiry_no_late_expiry",
        kind="safety",
        description="30分以上の経過時間で期限切れになる",
        formula=z3.And(
            ELAPSED_RELATION,
            ELAPSED_MS >= TIMEOUT_MILLISECONDS,
            z3.Not(IMPL_EXPIRED),
        ),
        expected="unsat",
        source=session_source,
    )
    _add(
        checks,
        check_id="session_expiry_before_last_access_not_expired",
        kind="safety",
        description="最終アクセスより前の現在時刻を期限切れにしない",
        formula=z3.And(ELAPSED_RELATION, ELAPSED_MS < 0, IMPL_EXPIRED),
        expected="unsat",
        source=session_source,
    )
    _add(
        checks,
        check_id="session_expiry_witness_1799999_not_expired",
        kind="witness",
        description="30分の1ミリ秒前は期限切れでない",
        formula=z3.And(
            LAST_MS == 0,
            NOW_MS == TIMEOUT_MILLISECONDS - 1,
            ELAPSED_MS == TIMEOUT_MILLISECONDS - 1,
            z3.Not(IMPL_EXPIRED),
        ),
        expected="sat",
        source=session_source,
    )
    _add(
        checks,
        check_id="session_expiry_witness_1800000_expired",
        kind="witness",
        description="ちょうど30分は期限切れである",
        formula=z3.And(
            LAST_MS == 0,
            NOW_MS == TIMEOUT_MILLISECONDS,
            ELAPSED_MS == TIMEOUT_MILLISECONDS,
            IMPL_EXPIRED,
        ),
        expected="sat",
        source=session_source,
    )

    _add(
        checks,
        check_id="extension_matches_declared_spec",
        kind="equivalence",
        description="認証済み・成功・業務APIだけ延長する規則が宣言と一致する",
        formula=z3.And(STATUS_RANGE, IMPL_EXTENDS != SPEC_EXTENDS),
        expected="unsat",
        source=extension_source,
    )
    _add(
        checks,
        check_id="extension_requires_authentication",
        kind="safety",
        description="未認証の要求は延長しない",
        formula=z3.And(z3.Not(AUTHENTICATED), STATUS_RANGE, IMPL_EXTENDS),
        expected="unsat",
        source=extension_source,
    )
    _add(
        checks,
        check_id="extension_never_for_auth_api",
        kind="safety",
        description="認証APIの成功応答は延長しない",
        formula=z3.And(
            AUTHENTICATED,
            STATUS_RANGE,
            z3.PrefixOf(AUTH_API_PREFIX, PATH),
            IMPL_EXTENDS,
        ),
        expected="unsat",
        source=extension_source,
    )
    _add(
        checks,
        check_id="extension_never_for_failure",
        kind="safety",
        description="4xx以上の業務API応答は延長しない",
        formula=z3.And(
            AUTHENTICATED,
            STATUS >= 400,
            STATUS <= HTTP_STATUS_MAX,
            z3.PrefixOf(BUSINESS_API_PREFIX, PATH),
            IMPL_EXTENDS,
        ),
        expected="unsat",
        source=extension_source,
    )
    extension_witnesses = [
        (
            "extension_witness_success_business_api",
            "認証済みの成功した業務APIは延長する",
            z3.StringVal("/api/reports"),
            200,
            True,
        ),
        (
            "extension_witness_status_399_extends",
            "399は成功扱いで延長する",
            z3.StringVal("/api/reports"),
            399,
            True,
        ),
        (
            "extension_witness_status_400_does_not_extend",
            "400は延長しない",
            z3.StringVal("/api/reports"),
            400,
            False,
        ),
        (
            "extension_witness_auth_prefix_excluded",
            "/api/auth/me は認証APIとして延長しない",
            z3.StringVal("/api/auth/me"),
            200,
            False,
        ),
        (
            "extension_witness_non_auth_prefix_extends",
            "/api/authx は認証APIではないため業務APIとして延長する",
            z3.StringVal("/api/authx"),
            200,
            True,
        ),
    ]
    for check_id, description, path, status, extends in extension_witnesses:
        expected_formula = IMPL_EXTENDS if extends else z3.Not(IMPL_EXTENDS)
        _add(
            checks,
            check_id=check_id,
            kind="witness",
            description=description,
            formula=z3.And(
                AUTHENTICATED, PATH == path, STATUS == status, expected_formula
            ),
            expected="sat",
            source=extension_source,
        )

    mutant_login_max = z3.substitute(
        IMPL_VALIDATION,
        (z3.IntVal(LOGIN_ID_MAX_CODEPOINTS), z3.IntVal(79)),
    )
    _add(
        checks,
        check_id="negative_control_login_max_79",
        kind="negative-control",
        description="ログインID上限を79へ変えた変異を検出できる",
        formula=z3.And(
            _case("a" * 80, "secret"),
            SPEC_VALIDATION == ACCEPT,
            mutant_login_max != SPEC_VALIDATION,
        ),
        expected="sat",
        source="intentional mutant of LoginService.validate",
    )
    mutant_password_control = z3.substitute(
        IMPL_VALIDATION,
        (
            z3.InRe(PASSWORD, PASSWORD_CONTAINS_FORBIDDEN_RE),
            z3.BoolVal(False),
        ),
    )
    _add(
        checks,
        check_id="negative_control_password_control_allowed",
        kind="negative-control",
        description="パスワード禁止文字の検査を外した変異を検出できる",
        formula=z3.And(
            _case("employee001", "pass\nword"),
            SPEC_VALIDATION == PASSWORD_INVALID_CHARACTERS,
            mutant_password_control != SPEC_VALIDATION,
        ),
        expected="sat",
        source="intentional mutant of LoginService.validate",
    )
    mutant_strict_gt = z3.Not(NOW_MS <= LAST_MS + TIMEOUT_MILLISECONDS)
    _add(
        checks,
        check_id="negative_control_session_strict_gt",
        kind="negative-control",
        description="期限境界を「30分超」に変えた変異を検出できる",
        formula=z3.And(
            ELAPSED_RELATION,
            LAST_MS == 0,
            NOW_MS == TIMEOUT_MILLISECONDS,
            ELAPSED_MS == TIMEOUT_MILLISECONDS,
            z3.Not(mutant_strict_gt),
            SPEC_EXPIRED,
        ),
        expected="sat",
        source="intentional mutant of SessionActivityPolicy.isExpired",
    )
    mutant_auth_allowed = z3.And(
        AUTHENTICATED, STATUS < 400, z3.PrefixOf(BUSINESS_API_PREFIX, PATH)
    )
    _add(
        checks,
        check_id="negative_control_auth_api_allowed",
        kind="negative-control",
        description="認証APIの除外を外した変異を検出できる",
        formula=z3.And(
            AUTHENTICATED,
            PATH == z3.StringVal("/api/auth/me"),
            STATUS == 200,
            z3.Not(SPEC_EXTENDS),
            mutant_auth_allowed,
        ),
        expected="sat",
        source="intentional mutant of SessionActivityPolicy.extendsSession",
    )
    mutant_failure_extends = z3.And(
        AUTHENTICATED,
        STATUS <= 400,
        z3.PrefixOf(BUSINESS_API_PREFIX, PATH),
        z3.Not(z3.PrefixOf(AUTH_API_PREFIX, PATH)),
    )
    _add(
        checks,
        check_id="negative_control_failure_extends",
        kind="negative-control",
        description="400も延長する変異を検出できる",
        formula=z3.And(
            AUTHENTICATED,
            PATH == z3.StringVal("/api/reports"),
            STATUS == 400,
            z3.Not(SPEC_EXTENDS),
            mutant_failure_extends,
        ),
        expected="sat",
        source="intentional mutant of SessionActivityPolicy.extendsSession",
    )
    return checks


def _resolve_output(output):
    path = Path(output)
    if not path.is_absolute():
        path = (ROOT / path).resolve()
    return path


def _display_path(path):
    try:
        return path.relative_to(ROOT).as_posix()
    except ValueError:
        return str(path)


def build_report():
    checks = _build_checks()
    results = [_run_one(check) for check in checks]
    passed = sum(1 for item in results if item["result"] == "passed")
    summary = {
        "total": len(results),
        "passed": passed,
        "failed": len(results) - passed,
        "unsat": sum(1 for item in results if item["actual"] == "unsat"),
        "sat": sum(1 for item in results if item["actual"] == "sat"),
        "unknown": sum(1 for item in results if item["actual"] == "unknown"),
    }
    return {
        "schemaVersion": 1,
        "status": "passed" if summary["failed"] == 0 else "failed",
        "tool": {
            "name": "Z3",
            "package": "z3-solver",
            "packageVersion": _package_version(),
            "solverVersion": z3.get_version_string(),
            "python": platform.python_version(),
        },
        "executedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "git": _git_state(),
        "sources": _source_hashes(),
        "assumptions": [
            "入力はUnicodeスカラー値の列として扱い、UTF-16コード単位や不正サロゲートの例外は扱わない。",
            "入力長はコードポイント数、時刻はミリ秒整数で扱う。",
            "セッション期限の検査は認証済みセッションが存在する場合を対象とする。",
            "HTTPステータスは100〜599の範囲だけを検査する。",
            "BCrypt、DB、HTTP、セッションID再生成、同時要求、画面はモデル外である。",
            "文字種regexは基本設計の範囲を写したもので、Java regexとの差は単体テストで確認する。",
        ],
        "bounds": {
            "loginId": "任意のUnicodeスカラー文字列（コードポイント数で判定）",
            "password": "任意のUnicodeスカラー文字列（コードポイント数で判定）",
            "sessionTime": "任意の整数ミリ秒。30分=1800000ミリ秒",
            "httpStatus": "100〜599",
            "path": "任意の文字列。認証APIは/api/auth/接頭辞",
            "solverTimeoutMs": SOLVER_TIMEOUT_MS,
        },
        "checks": results,
        "summary": summary,
    }


def verify(*, write_json=True, output=DEFAULT_EVIDENCE, quiet=False):
    report = build_report()
    summary = report["summary"]
    path = _resolve_output(output)
    if write_json:
        path.parent.mkdir(parents=True, exist_ok=True)
        with path.open("w", encoding="utf-8", newline="\n") as handle:
            json.dump(report, handle, ensure_ascii=False, indent=2)
            handle.write("\n")

    if not quiet:
        for item in report["checks"]:
            print(f"{item['id']}: {item['actual']} (expected {item['expected']})")
        print(
            f"formal verification: {summary['passed']}/{summary['total']} passed, "
            f"unsat={summary['unsat']}, sat={summary['sat']}, unknown={summary['unknown']}"
        )
        for item in report["checks"]:
            if item["result"] != "passed":
                print(f"FAILED: {item['id']} actual={item['actual']}")
                if "counterexample" in item:
                    print(f"  counterexample: {item['counterexample']}")
                if "reasonUnknown" in item:
                    print(f"  reason: {item['reasonUnknown']}")
        if write_json:
            print(f"evidence: {_display_path(path)}")
    return 0 if report["status"] == "passed" else 1


def _package_version():
    try:
        return metadata.version("z3-solver")
    except metadata.PackageNotFoundError:
        return None


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--json", type=Path, default=DEFAULT_EVIDENCE)
    args = parser.parse_args(argv)
    return verify(output=args.json)


if __name__ == "__main__":
    raise SystemExit(main())
