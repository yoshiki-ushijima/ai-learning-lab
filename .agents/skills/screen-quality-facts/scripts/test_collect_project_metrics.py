"""機能別集計の範囲と指摘の文字列条件を検証する。"""
import importlib.util
from pathlib import Path
import tempfile
import unittest

FILE = Path(__file__).with_name("collect-project-metrics.py")
SPEC = importlib.util.spec_from_file_location("quality_metrics", FILE)
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class MetricsTest(unittest.TestCase):
    def test_cloc_command_supports_native_windows_executable(self):
        cloc = Path("C:/tools/cloc.exe")
        self.assertEqual(MODULE.cloc_command(cloc), [str(cloc)])

    def test_cloc_command_supports_perl_script(self):
        cloc = Path("/tools/cloc")
        self.assertEqual(MODULE.cloc_command(cloc), ["perl", str(cloc)])

    def test_issue_mapping_uses_exact_case_ids_and_explicit_status_words(self):
        cases = {"cases": [{"id": "TC-1"}, {"id": "TC-2"}]}
        issues = {"issues": [
            {"id": "A", "cases": ["TC-1", "TC-2"], "status": "修正済み"},
            {"id": "B", "cases": ["TC-2"], "status": "未修正"},
            {"id": "C", "cases": ["TC-1..TC-2"], "status": "修正済み"},
            {"id": "D", "cases": ["TC-2"], "status": "撤回"},
        ]}
        result = MODULE.issue_counts(cases, issues)
        self.assertEqual([x["id"] for x in result], ["A", "B", "D"])
        self.assertEqual([x["counted"] for x in result], [True, False, False])

    def test_targets_only_select_configured_sources(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            (root / "src").mkdir()
            (root / "src" / "Search.ts").write_text("x", encoding="utf-8")
            (root / "src" / "Write.ts").write_text("y", encoding="utf-8")
            scope = {"search": {"sources": {"frontend": ["src/*Search*.ts"]}}}
            selected = MODULE.targets(root, scope, "search", "frontend")
            self.assertEqual([x.name for x in selected], ["Search.ts"])

    def test_pointer_requires_existing_record(self):
        self.assertEqual(MODULE.pointer({"a": {"b": 4}}, "/a/b"), 4)
        with self.assertRaises(KeyError):
            MODULE.pointer({"a": {}}, "/a/missing")


if __name__ == "__main__":
    unittest.main()
