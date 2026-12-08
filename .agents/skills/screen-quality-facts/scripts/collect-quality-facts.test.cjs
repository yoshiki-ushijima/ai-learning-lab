"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { spawnSync } = require("node:child_process");

const collector = path.join(__dirname, "collect-quality-facts.cjs");
function fixture(t) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), "quality-facts-"));
  t.after(() => {
    assert.equal(
      path.dirname(fs.realpathSync(root)),
      fs.realpathSync(os.tmpdir()),
    );
    assert.ok(path.basename(root).startsWith("quality-facts-"));
    fs.rmSync(root, { recursive: true, force: true });
  });
  return root;
}
function run(root, ...extra) {
  return spawnSync(
    process.execPath,
    [
      collector,
      "--project-root",
      root,
      "--case-file",
      "cases.json",
      "--screen",
      "画面 A",
      "--output",
      "facts.json",
      ...extra,
    ],
    { encoding: "utf8" },
  );
}
test("指定した事実のみを転記し、欠落とnull・出典・機能範囲を維持する", (t) => {
  const root = fixture(t);
  fs.writeFileSync(
    path.join(root, "cases.json"),
    JSON.stringify({
      cases: [
        {
          id: "C-1",
          title: "表示",
          scope: "機能",
          acceptanceIds: ["AC-1"],
          execution: null,
          input: "secret-do-not-copy",
        },
      ],
    }),
  );
  const result = run(root);
  assert.equal(result.status, 0, result.stderr);
  const value = JSON.parse(fs.readFileSync(path.join(root, "facts.json")));
  assert.equal(value.cases[0].pointer, "/cases/0");
  assert.equal(value.cases[0].fields.execution, null);
  assert.ok(value.cases[0].missingFields.includes("agreement"));
  assert.equal(value.collection.source.path, "cases.json");
  assert.match(value.collection.source.sha256, /^[a-f0-9]{64}$/);
  assert.match(value.collection.scopeNotice, /画面との対応は未確認/);
  assert.ok(!JSON.stringify(value).includes("secret-do-not-copy"));
});
test("自由記述内の構造化入力や資格情報は値ごと除外し、通常の参照と欠落は保持する", (t) => {
  const root = fixture(t);
  fs.writeFileSync(
    path.join(root, "cases.json"),
    JSON.stringify({
      cases: [
        {
          id: "RE-TC-1",
          title: '入力例 {"password":"fixture-secret-a"}',
          designSources: ["設計#input"],
          resultEvidence: "token=fixture-secret-b",
          agreement: { unknown: "fixture-secret-c" },
        },
        {
          id: "RE-TC-2",
          title: "パスワードが未入力の場合",
          designSources: ["設計#input"],
          execution: null,
        },
      ],
    }),
  );
  const result = run(root);
  assert.equal(result.status, 0, result.stderr);
  const text = fs.readFileSync(path.join(root, "facts.json"), "utf8");
  const data = JSON.parse(text);
  assert.ok(!text.includes("fixture-secret"));
  assert.deepEqual(data.cases[0].excludedFields.sort(), [
    "agreement",
    "resultEvidence",
    "title",
  ]);
  assert.ok(data.cases[0].missingFields.includes("execution"));
  assert.deepEqual(data.cases[0].fields.designSources, ["設計#input"]);
  assert.equal(data.cases[1].fields.title, "パスワードが未入力の場合");
  assert.equal(data.cases[1].fields.execution, null);
});
test("同じ入力は元の収集時刻と出力を維持し、変更がある場合は上書きしない", (t) => {
  const root = fixture(t);
  const source = path.join(root, "cases.json");
  const output = path.join(root, "facts.json");
  fs.writeFileSync(source, JSON.stringify({ cases: [{ id: "C-1" }] }));
  assert.equal(run(root).status, 0);
  const previous = fs.readFileSync(output, "utf8");
  const second = run(root);
  assert.equal(second.status, 0, second.stderr);
  assert.match(second.stdout, /reused/);
  assert.equal(fs.readFileSync(output, "utf8"), previous);
  fs.writeFileSync(source, JSON.stringify({ cases: [{ id: "C-2" }] }));
  assert.notEqual(run(root).status, 0);
  assert.equal(fs.readFileSync(output, "utf8"), previous);
});
test("出力生成後にGit状態が変わっても、初回の状態を保存して再利用する", (t) => {
  const root = fixture(t);
  const git = (...args) =>
    spawnSync("git", ["-C", root, ...args], { encoding: "utf8" });
  assert.equal(git("init").status, 0);
  fs.writeFileSync(
    path.join(root, "cases.json"),
    JSON.stringify({ cases: [{ id: "C-1" }] }),
  );
  assert.equal(git("add", "cases.json").status, 0);
  const commit = git(
    "-c",
    "user.name=Test",
    "-c",
    "user.email=test@example.invalid",
    "commit",
    "-m",
    "fixture",
  );
  assert.equal(commit.status, 0, commit.stderr);
  assert.equal(run(root).status, 0);
  const output = path.join(root, "facts.json");
  const previous = fs.readFileSync(output, "utf8");
  assert.equal(JSON.parse(previous).collection.workspace.dirty, false);
  fs.writeFileSync(path.join(root, "view.html"), "generated");
  const rerun = run(root);
  assert.equal(rerun.status, 0, rerun.stderr);
  assert.match(rerun.stdout, /reused/);
  assert.equal(fs.readFileSync(output, "utf8"), previous);
});
test("検証結果は対象の限られた属性と出典を転記し、存在しない結果を未確認とする", (t) => {
  const root = fixture(t);
  fs.writeFileSync(
    path.join(root, "cases.json"),
    JSON.stringify({ cases: [] }),
  );
  fs.writeFileSync(
    path.join(root, "verification.json"),
    JSON.stringify({
      work: "WORK-X",
      feature: "feature",
      sourceState: "source snapshot",
      normal: {
        backend: { tests: 4, failures: 1, secret: "omit" },
        e2e: { selection: ["report-search", "auth"], passed: 3 },
      },
    }),
  );
  const result = run(root, "--verification-file", "verification.json");
  assert.equal(result.status, 0, result.stderr);
  const value = JSON.parse(fs.readFileSync(path.join(root, "facts.json")));
  assert.equal(value.verification.source.path, "verification.json");
  assert.equal(value.verification.records[0].fields.failures, 1);
  assert.equal(value.verification.records[1].status, "未確認");
  assert.deepEqual(value.verification.records[2].fields.selection, [
    "report-search",
    "auth",
  ]);
  assert.equal(value.verification.fields.sourceState, "source snapshot");
  assert.ok(!JSON.stringify(value).includes("secret"));
});
test("WORK-126形式の記録日時・測定値を元の範囲で抽出し、不正な記録は拒否する", (t) => {
  const root = fixture(t);
  fs.writeFileSync(
    path.join(root, "cases.json"),
    JSON.stringify({ cases: [] }),
  );
  const source = path.join(root, "verification.json");
  fs.writeFileSync(
    source,
    JSON.stringify({
      work: "WORK-126",
      recordedAt: "2026-10-25T13:27:38.857Z",
      backend: { tests: 255, coverage: { line: 97.89 }, secret: "SECRET" },
      frontend: {
        tests: 109,
        coverage: {
          lines: { total: 440, covered: 439, skipped: 0, pct: 99.77 },
        },
      },
      browser: { tests: 23, widths: [360, 768, 1280] },
      commands: ["SECRET"],
    }),
  );
  const result = run(
    root,
    "--verification-file",
    "verification.json",
    "--verification-format",
    "login-work-126",
  );
  assert.equal(result.status, 0, result.stderr);
  const value = JSON.parse(fs.readFileSync(path.join(root, "facts.json")));
  assert.equal(value.verification.format, "login-work-126");
  assert.equal(
    value.verification.fields.recordedAt,
    "2026-10-25T13:27:38.857Z",
  );
  assert.equal(
    value.verification.records.find((x) => x.pointer === "/backend/coverage")
      .fields.line,
    97.89,
  );
  assert.equal(
    value.verification.records.find(
      (x) => x.pointer === "/frontend/coverage/lines",
    ).fields.total,
    440,
  );
  assert.equal(
    value.verification.records.find(
      (x) => x.pointer === "/frontend/coverage/functions",
    ).status,
    "未確認",
  );
  assert.ok(!JSON.stringify(value).includes("SECRET"));
  fs.unlinkSync(path.join(root, "facts.json"));
  fs.writeFileSync(
    source,
    JSON.stringify({ work: "WORK-126", recordedAt: "date" }),
  );
  assert.notEqual(
    run(
      root,
      "--verification-file",
      "verification.json",
      "--verification-format",
      "login-work-126",
    ).status,
    0,
  );
  assert.equal(fs.existsSync(path.join(root, "facts.json")), false);
  fs.writeFileSync(
    source,
    JSON.stringify({ work: "WORK-126", recordedAt: "date", backend: {} }),
  );
  assert.notEqual(
    run(
      root,
      "--verification-file",
      "verification.json",
      "--verification-format",
      "login-work-126",
    ).status,
    0,
  );
});
test("不正入力、重複ID、範囲外入力、既存出力を拒否する", (t) => {
  const root = fixture(t);
  const source = path.join(root, "cases.json");
  fs.writeFileSync(
    source,
    JSON.stringify({ cases: [{ id: "C" }, { id: "C" }] }),
  );
  assert.notEqual(run(root).status, 0);
  assert.ok(!fs.existsSync(path.join(root, "facts.json")));
  fs.writeFileSync(source, "{bad");
  assert.notEqual(run(root).status, 0);
  assert.ok(!fs.existsSync(path.join(root, "facts.json")));
  const other = fixture(t);
  fs.writeFileSync(
    path.join(other, "outside.json"),
    JSON.stringify({ cases: [] }),
  );
  assert.notEqual(
    spawnSync(process.execPath, [
      collector,
      "--project-root",
      root,
      "--case-file",
      path.join(other, "outside.json"),
      "--screen",
      "x",
      "--output",
      "facts.json",
    ]).status,
    0,
  );
  fs.writeFileSync(source, JSON.stringify({ cases: [] }));
  fs.writeFileSync(path.join(root, "facts.json"), "user content");
  assert.notEqual(run(root).status, 0);
  assert.equal(
    fs.readFileSync(path.join(root, "facts.json"), "utf8"),
    "user content",
  );
});
