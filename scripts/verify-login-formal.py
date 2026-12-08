#!/usr/bin/env python3
"""Run the S-001 login formal verification.

This is a thin entry point. The models, checks, assumptions, and evidence
writer live in formal/login so the declared and implementation models stay
separate from this command.
"""

from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

from formal.login.checks import main  # noqa: E402


if __name__ == "__main__":
    raise SystemExit(main())
