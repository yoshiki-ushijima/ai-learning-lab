#!/usr/bin/env python3
"""既存の試験記録・指摘記録・機能別ソースから事実を集計する。"""
import argparse
import copy
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile


def digest(data):
    return hashlib.sha256(data).hexdigest()


def file_in_root(root, name):
    candidate = (root / name).resolve(strict=True)
    candidate.relative_to(root)
    if not candidate.is_file():
        raise ValueError(f"Not a file: {name}")
    return candidate


def read_json(root, name):
    file = file_in_root(root, name)
    data = file.read_bytes()
    return json.loads(data.decode("utf-8-sig")), {"path": file.relative_to(root).as_posix(), "sha256": digest(data)}


def pointer(data, value):
    if not isinstance(value, str) or not value.startswith("/"):
        raise ValueError("JSON pointer must start with /")
    for part in value[1:].split("/"):
        data = data[part.replace("~1", "/").replace("~0", "~")]
    return data


def issue_counts(cases, issues):
    ids = [item["id"] for item in cases["cases"]]
    if not ids or len(set(ids)) != len(ids):
        raise ValueError("Cases must have unique IDs")
    wanted = set(ids)
    matched = []
    seen = set()
    for issue in issues["issues"]:
        linked = issue.get("cases", [])
        if not isinstance(linked, list):
            raise ValueError("Issue cases must be a list")
        if not any(case in wanted for case in linked):
            continue
        issue_id = issue["id"]
        if issue_id in seen:
            raise ValueError("Duplicate issue ID")
        seen.add(issue_id)
        status = issue["status"]
        if not isinstance(status, str):
            raise ValueError("Issue status must be a string")
        positive = any(word in status for word in ("修正済み", "修正・", "是正・", "是正済み", "反映済み"))
        negative = any(word in status for word in ("未修正", "修正不要", "修正保留", "未対応", "未反映"))
        matched.append({"id": issue_id, "status": status, "counted": positive and not negative})
    return matched


def targets(root, scopes, feature, kind):
    patterns = scopes[feature]["sources"][kind]
    chosen = set()
    for pattern in patterns:
        matches = [item for item in root.glob(pattern) if item.is_file()]
        if not matches:
            raise ValueError(f"Empty source pattern: {pattern}")
        for item in matches:
            actual = item.resolve(strict=True)
            actual.relative_to(root)
            chosen.add(actual)
    if not chosen:
        raise ValueError(f"No sources for {feature}/{kind}")
    return sorted(chosen)


def cloc_command(cloc):
    if cloc.suffix.lower() == ".exe":
        return [str(cloc)]
    return ["perl", str(cloc)]


def measure(root, cloc, files):
    before = {name: digest(name.read_bytes()) for name in files}
    with tempfile.TemporaryDirectory(prefix="quality-metrics-") as tmp:
        listing = Path(tmp) / "files.txt"
        output = Path(tmp) / "cloc.json"
        listing.write_text("\n".join(name.as_posix() for name in files) + "\n", encoding="utf-8")
        subprocess.run([*cloc_command(cloc), f"--list-file={listing}", "--by-file", "--json", f"--out={output}", "--skip-uniqueness", "--quiet"], cwd=root, check=True)
        result = json.loads(output.read_text(encoding="utf-8"))
    actual = {Path(key).resolve(): value for key, value in result.items() if key not in ("header", "SUM")}
    if set(actual) != set(files):
        raise ValueError("cloc output does not match the selected source files")
    entries = []
    for name in files:
        if digest(name.read_bytes()) != before[name]:
            raise ValueError(f"Source changed during measurement: {name}")
        code = actual[name]["code"]
        if not isinstance(code, int) or code < 0:
            raise ValueError("Invalid cloc code count")
        entries.append({"path": name.relative_to(root).as_posix(), "sha256": before[name], "steps": code})
    return {"steps": sum(item["steps"] for item in entries), "files": entries}


def collect(root, spec, spec_source, cloc):
    scopes, scope_source = read_json(root, "scripts/test-scopes.json")
    cases, cases_source = read_json(root, spec["cases"])
    issues, issues_source = read_json(root, spec["issues"])
    feature = spec["feature"]
    matches = issue_counts(cases, issues)
    tests = {}
    for kind in ("frontend", "backend"):
        item = spec["tests"][kind]
        if item is None:
            tests[kind] = None
            continue
        source, source_info = read_json(root, item["path"])
        value = pointer(source, item["pointer"])
        recorded_at = pointer(source, item["timePointer"])
        if not isinstance(value, int) or isinstance(value, bool) or value < 0 or not isinstance(recorded_at, str):
            raise ValueError("Invalid test count or recorded time")
        tests[kind] = {"count": value, "source": source_info, "pointer": item["pointer"], "recordedAt": recorded_at, "scope": item["scope"]}
    return {
        "schemaVersion": "project-quality-metrics/1",
        "measuredAt": datetime.now(timezone.utc).isoformat(),
        "feature": feature,
        "specSource": spec_source,
        "tests": tests,
        "issues": {
            "count": sum(item["counted"] for item in matches),
            "linkedCount": len(matches),
            "rule": "ケースIDが直接一致し、状態欄に「修正済み」「修正・」「是正・」「是正済み」「反映済み」のいずれかを含み、「未修正」「修正不要」「修正保留」「未対応」「未反映」を含まない記録",
            "matches": matches,
            "casesSource": cases_source,
            "issuesSource": issues_source,
        },
        "steps": {
            "definition": "cloc code列。コメントのみの行と空行を除く物理行。",
            "scopeSource": scope_source,
            "tool": {"name": "cloc", "sha256": digest(cloc.read_bytes())},
            "frontend": measure(root, cloc, targets(root, scopes, feature, "frontend")),
            "backend": measure(root, cloc, targets(root, scopes, feature, "backend")),
        },
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--project-root", required=True)
    parser.add_argument("--spec", required=True)
    parser.add_argument("--cloc", required=True)
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    root = Path(args.project_root).resolve(strict=True)
    spec, spec_source = read_json(root, args.spec)
    cloc = file_in_root(root, args.cloc)
    result = collect(root, spec, spec_source, cloc)
    output = Path(args.output)
    if not output.is_absolute():
        output = root / output
    parent = output.parent.resolve(strict=True)
    parent.relative_to(root)
    output = parent / output.name
    if output.exists() or output.is_symlink():
        if output.is_symlink() or not output.is_file():
            raise ValueError("Output must not be a symlink")
        old = json.loads(output.read_text(encoding="utf-8"))
        previous, current = copy.deepcopy(old), copy.deepcopy(result)
        previous.pop("measuredAt", None)
        current.pop("measuredAt", None)
        if previous != current:
            raise ValueError("Output differs; refusing to overwrite")
        print("Unchanged: reused existing output")
        return
    with output.open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(result, stream, ensure_ascii=False, indent=2)
        stream.write("\n")
    print(f"Collected metrics: {output.relative_to(root).as_posix()}")


if __name__ == "__main__":
    main()
