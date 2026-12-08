"""Tests for the login formal verification tooling.

These tests run the same Z3 checks as the evidence generator. They are
separate from the product unit tests because they require the pinned
z3-solver package.
"""

from __future__ import annotations

import hashlib
import json
import tempfile
import unittest
from pathlib import Path

from formal.login.checks import ROOT, build_report, verify


class FormalChecksTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.report = build_report()
        cls.checks = {item["id"]: item for item in cls.report["checks"]}

    def test_all_checks_pass(self):
        self.assertEqual("passed", self.report["status"])
        self.assertEqual(0, self.report["summary"]["failed"])
        self.assertEqual(0, self.report["summary"]["unknown"])
        self.assertGreaterEqual(self.report["summary"]["total"], 40)

    def test_unique_check_ids(self):
        ids = [item["id"] for item in self.report["checks"]]
        self.assertEqual(len(ids), len(set(ids)))

    def test_equivalence_checks_are_unsat(self):
        equivalence = [
            item
            for item in self.report["checks"]
            if item["kind"] == "equivalence"
        ]
        self.assertTrue(equivalence)
        for item in equivalence:
            self.assertEqual("unsat", item["actual"], item["id"])
            self.assertNotIn("counterexample", item, item["id"])

    def test_negative_controls_are_detected(self):
        controls = [
            item
            for item in self.report["checks"]
            if item["kind"] == "negative-control"
        ]
        self.assertGreaterEqual(len(controls), 5)
        for item in controls:
            self.assertEqual("sat", item["actual"], item["id"])
            self.assertIn("counterexample", item, item["id"])
            self.assertTrue(item["counterexample"], item["id"])

    def test_boundary_witnesses_exist(self):
        for check_id in (
            "validation_witness_accept_boundary_80_72",
            "validation_witness_login_81",
            "validation_witness_password_73",
            "session_expiry_witness_1799999_not_expired",
            "session_expiry_witness_1800000_expired",
            "extension_witness_status_399_extends",
            "extension_witness_status_400_does_not_extend",
            "extension_witness_auth_prefix_excluded",
            "extension_witness_non_auth_prefix_extends",
        ):
            self.assertEqual("sat", self.checks[check_id]["actual"], check_id)

    def test_forbidden_password_codepoints_are_mapped(self):
        ids = [
            item["id"]
            for item in self.report["checks"]
            if item["id"].startswith(
                "validation_mapping_forbidden_password_codepoint_"
            )
        ]
        self.assertEqual(10, len(ids))
        for code in (
            "0000",
            "0009",
            "000A",
            "000D",
            "001F",
            "007F",
            "0080",
            "009F",
            "2028",
            "2029",
        ):
            self.assertIn(
                f"validation_mapping_forbidden_password_codepoint_{code}", ids
            )

    def test_design_login_examples_are_mapped(self):
        ids = [item["id"] for item in self.report["checks"]]
        self.assertIn("validation_mapping_allowed_login_01", ids)
        self.assertIn("validation_mapping_rejected_login_01", ids)
        self.assertIn("validation_mapping_allowed_password_01", ids)

    def test_source_hashes_are_sha256(self):
        sources = self.report["sources"]
        for group in ("declared", "implementation", "models"):
            self.assertTrue(sources[group], group)
            for item in sources[group]:
                self.assertEqual(64, len(item["sha256"]), item["path"])
                int(item["sha256"], 16)

    def test_expected_sources_are_hashed(self):
        paths = {
            item["path"]
            for group in self.report["sources"].values()
            for item in group
        }
        self.assertIn(
            "backend/src/main/java/com/example/ailearninglab/auth/application/LoginService.java",
            paths,
        )
        self.assertIn(
            "backend/src/main/java/com/example/ailearninglab/auth/application/SessionActivityPolicy.java",
            paths,
        )
        self.assertIn(
            "backend/src/main/java/com/example/ailearninglab/auth/infrastructure/SessionExpiryFilter.java",
            paths,
        )

    def test_tool_version_is_recorded(self):
        tool = self.report["tool"]
        self.assertEqual("Z3", tool["name"])
        self.assertEqual("z3-solver", tool["package"])
        self.assertEqual("5.0.0.0", tool["packageVersion"])
        self.assertEqual("5.0.0", tool["solverVersion"])

    def test_assumptions_and_bounds_are_recorded(self):
        self.assertGreaterEqual(len(self.report["assumptions"]), 5)
        self.assertIn("solverTimeoutMs", self.report["bounds"])
        self.assertIn("loginId", self.report["bounds"])

    def test_evidence_is_json_serializable(self):
        text = json.dumps(self.report, ensure_ascii=False)
        decoded = json.loads(text)
        self.assertEqual("passed", decoded["status"])

    def test_verify_writes_evidence(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            path = Path(temp_dir) / "formal-verification.json"
            exit_code = verify(write_json=True, output=path, quiet=True)
            self.assertEqual(0, exit_code)
            data = json.loads(path.read_text(encoding="utf-8"))
            self.assertEqual("passed", data["status"])
            self.assertEqual(57, data["summary"]["total"])

    def test_evidence_does_not_write_by_default(self):
        self.assertTrue(Path(ROOT, "formal", "login", "checks.py").exists())
        self.assertFalse((ROOT / "formal-verification.json").exists())


if __name__ == "__main__":
    unittest.main()
