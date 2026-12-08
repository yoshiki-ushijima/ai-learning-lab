"""Deterministic checks for the formal verification CI job."""

from pathlib import Path
import unittest

import yaml


ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = ROOT / ".github" / "workflows" / "quality-harness.yml"


class FormalWorkflowTest(unittest.TestCase):
    def setUp(self):
        self.workflow = yaml.safe_load(WORKFLOW.read_text(encoding="utf-8"))

    def test_workflow_is_a_mapping_with_jobs(self):
        self.assertIsInstance(self.workflow, dict)
        self.assertIsInstance(self.workflow.get("jobs"), dict)

    def test_all_jobs_have_runs_on_and_steps(self):
        for name, job in self.workflow["jobs"].items():
            with self.subTest(job=name):
                self.assertIn("runs-on", job)
                self.assertIsInstance(job.get("steps"), list)
                self.assertGreater(len(job["steps"]), 0)
                for step in job["steps"]:
                    self.assertTrue("uses" in step or "run" in step, step)

    def test_formal_verification_job_runs_pinned_toolchain(self):
        job = self.workflow["jobs"]["formal-verification"]
        self.assertEqual(job["runs-on"], "ubuntu-latest")
        steps = job["steps"]

        python = next(s for s in steps if s.get("uses") == "actions/setup-python@v5")
        self.assertEqual(python["with"]["python-version"], "3.12.10")

        runs = [s.get("run", "") for s in steps]
        self.assertIn(
            "python -m pip install --disable-pip-version-check -r requirements-formal.txt",
            runs,
        )
        self.assertIn(
            "python -m unittest formal.login.test_checks formal.test_workflow -v",
            runs,
        )
        self.assertIn("python scripts/verify-login-formal.py", runs)

    def test_formal_evidence_is_uploaded_even_on_failure(self):
        steps = self.workflow["jobs"]["formal-verification"]["steps"]
        upload = next(
            s for s in steps if s.get("uses") == "actions/upload-artifact@v4"
        )
        self.assertEqual(upload["if"], "always()")
        self.assertEqual(
            upload["with"]["path"],
            "docs/設計書/テスト設計/ログイン/形式モデル検査/formal-verification.json",
        )


if __name__ == "__main__":
    unittest.main()
