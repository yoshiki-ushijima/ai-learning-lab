const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const crypto = require("node:crypto");
const { spawnSync } = require("node:child_process");
const { FIELDS, render } = require("./render-quality-facts.cjs");

function fixture() {
  return {
    schemaVersion: "screen-quality-facts/1",
    collection: {
      collectedAt: "2026-10-28T00:00:00Z",
      requestedScreen: "<img src=x onerror=alert(1)>",
      scopeNotice: "機能単位、画面への対応は未確認",
      omissionsNotice: "前提・入力・期待値・操作手順・コマンドは未収集",
      source: {
        path: 'cases/<script>alert("x")</script>.json',
        sha256: "a".repeat(64),
      },
      workspace: { description: "収集時点", commit: null, dirty: null },
    },
    cases: [
      {
        pointer: "/cases/0",
        fields: {
          id: "RE-TC-1",
          title: "<script>alert('x')</script>",
          execution: null,
          designSources: ["abc", "def"],
        },
        missingFields: FIELDS.filter(
          (f) => !["id", "title", "execution", "designSources"].includes(f),
        ),
      },
    ],
  };
}

test("出典と属性の値をエスケープし、null・配列・欠落を区別する", () => {
  const html = render(fixture());
  assert.ok(html.includes("&lt;script&gt;alert"));
  assert.ok(!html.includes("<script>"));
  assert.ok(!html.includes("<img src=x"));
  assert.ok(html.includes("/cases/0"));
  assert.ok(html.includes("<pre>null</pre>"));
  assert.ok(html.includes("出典に属性なし"));
  assert.ok(html.includes("&quot;abc&quot;"));
  assert.ok(html.includes("機能単位、画面への対応は未確認"));
  assert.ok(html.includes("<details><summary>RE-TC-1 — &lt;script&gt;"));
  assert.ok(!html.includes("<details open"));
});

test("WORK-126の出典範囲と数値、記録日時を区別して表示する", () => {
  const data = fixture();
  const defs = {
    "/backend": ["tests", "failures", "errors", "skipped", "pmd", "spotbugs"],
    "/backend/coverage": [
      "instruction",
      "branch",
      "line",
      "complexity",
      "method",
      "class",
    ],
    "/frontend": ["tests", "failures", "errors", "skipped"],
    ...Object.fromEntries(
      ["lines", "statements", "functions", "branches", "branchesTrue"].map(
        (name) => [
          `/frontend/coverage/${name}`,
          ["total", "covered", "skipped", "pct"],
        ],
      ),
    ),
    "/browser": [
      "tests",
      "states",
      "widths",
      "zooms",
      "independentMockPixelDifference",
    ],
  };
  data.verification = {
    format: "login-work-126",
    source: { path: "verification.json", sha256: "b".repeat(64) },
    fields: { work: "WORK-126", recordedAt: "2026-10-25T13:27:38.857Z" },
    missingFields: [],
    records: Object.entries(defs).map(([pointer, names]) => ({
      pointer,
      fields: pointer === "/backend" ? { tests: 255 } : {},
      missingFields:
        pointer === "/backend"
          ? names.filter((name) => name !== "tests")
          : names,
      ...(pointer === "/backend" ? {} : { status: "未確認" }),
    })),
  };
  const html = render(data);
  assert.ok(html.includes("2026-10-25T13:27:38.857Z"));
  assert.ok(html.includes("/backend/coverage"));
  assert.ok(html.includes("<pre>255</pre>"));
  assert.ok(html.includes("単位・対象・分母"));
  assert.ok(html.includes("今回の測定日時ではありません"));
  data.verification.records[0].fields.extra = "invalid";
  assert.throws(() => render(data), /未対応/);
});

test("未知項目、欠落状態の矛盾や重複ポインターを拒否する", () => {
  const a = fixture();
  a.cases[0].fields.unknown = "x";
  assert.throws(() => render(a), /未対応/);
  const b = fixture();
  b.cases[0].missingFields.push("execution");
  assert.throws(() => render(b), /欠落フィールド/);
  const c = fixture();
  c.cases.push(c.cases[0]);
  assert.throws(() => render(c), /重複/);
});

test("除外値と旧データ内の疑わしい値を隠し、出典ポインターと理由を表示する", () => {
  const data = fixture();
  data.cases[0].fields.title = '入力例 {"password":"fixture-secret-a"}';
  data.cases[0].excludedFields = ["resultEvidence"];
  data.cases[0].missingFields = data.cases[0].missingFields.filter(
    (field) => field !== "resultEvidence",
  );
  const html = render(data);
  assert.ok(!html.includes("fixture-secret-a"));
  assert.ok(html.includes("名称は安全上非掲載"));
  assert.ok(html.includes("/cases/0/title"));
  assert.ok(html.includes("/cases/0/resultEvidence"));
  assert.ok(html.includes("安全上非掲載"));
  assert.ok(html.includes("検出には漏れがあります"));
  data.cases[0].excludedFields.push("execution");
  assert.throws(() => render(data), /除外フィールド/);
});

test("機能単位の検証結果と欠落を出典付きで表示する", () => {
  const data = fixture();
  const resultFields = [
    "tests",
    "failures",
    "errors",
    "skipped",
    "failed",
    "passed",
    "selection",
    "report",
    "screenshots",
  ];
  data.verification = {
    source: { path: "verification-results.json", sha256: "b".repeat(64) },
    fields: { work: "WORK-134", feature: "report-search" },
    missingFields: ["completedAt", "sourceState"],
    records: [
      {
        pointer: "/normal/backend",
        fields: { tests: 41, failures: 0 },
        missingFields: resultFields.filter(
          (f) => !["tests", "failures"].includes(f),
        ),
      },
      {
        pointer: "/normal/frontend",
        fields: { failed: 2 },
        missingFields: resultFields.filter((f) => f !== "failed"),
      },
      {
        pointer: "/normal/e2e",
        fields: {},
        missingFields: resultFields,
        status: "未確認",
      },
    ],
  };
  const html = render(data);
  assert.ok(html.includes("機能単位の記録です。指定画面への対応は未確認"));
  assert.ok(html.includes("verification-results.json"));
  assert.ok(html.includes("/normal/backend"));
  assert.ok(html.includes("<pre>41</pre>"));
  assert.ok(html.includes("<pre>2</pre>"));
  assert.ok(html.includes("未確認"));
  assert.ok(!html.includes("総合評価：合格"));
  data.verification.records[2].fields.passed = 3;
  assert.throws(() => render(data), /欠落フィールド/);
});

test("既存HTMLと入力を上書きせず、異常な入力から出力を作らない", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "quality-facts-render-"));
  try {
    const input = path.join(dir, "in.json");
    const output = path.join(dir, "out.html");
    const script = path.join(__dirname, "render-quality-facts.cjs");
    const run = (source, destination) =>
      spawnSync(process.execPath, [script, source, destination], {
        encoding: "utf8",
      });
    fs.writeFileSync(input, JSON.stringify(fixture()));
    fs.writeFileSync(output, "手編集");
    assert.notEqual(run(input, output).status, 0);
    assert.equal(fs.readFileSync(output, "utf8"), "手編集");
    const before = fs.readFileSync(input, "utf8");
    assert.notEqual(run(input, input).status, 0);
    assert.equal(fs.readFileSync(input, "utf8"), before);
    const generated = path.join(dir, "generated.html");
    assert.equal(run(input, generated).status, 0);
    const generatedBefore = fs.readFileSync(generated, "utf8");
    assert.equal(run(input, generated).status, 0);
    assert.equal(fs.readFileSync(generated, "utf8"), generatedBefore);
    fs.writeFileSync(input, "{}");
    const newOutput = path.join(dir, "new.html");
    assert.notEqual(run(input, newOutput).status, 0);
    assert.equal(fs.existsSync(newOutput), false);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test("プロジェクト内の実在する出典のみ相対リンクを付ける", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "quality-facts-links-"));
  try {
    const source = path.join(dir, "出典.json");
    const reportDir = path.join(dir, "report");
    fs.mkdirSync(reportDir);
    fs.writeFileSync(source, "{}");
    const data = fixture();
    data.collection.source.path = "出典.json";
    const options = { root: dir, output: path.join(reportDir, "report.html") };
    const linked = render(data, options);
    assert.ok(linked.includes('href="../%E5%87%BA%E5%85%B8.json"'));
    assert.ok(linked.includes("収集時のSHA-256と不一致"));
    data.collection.source.sha256 = crypto
      .createHash("sha256")
      .update("{}")
      .digest("hex");
    assert.ok(render(data, options).includes("収集時のSHA-256と一致"));
    fs.unlinkSync(source);
    assert.ok(render(data, options).includes("出典状態: 存在しない"));
    data.collection.source.path = "../outside.json";
    const unlinked = render(data, options);
    assert.ok(!unlinked.includes('href="../outside.json"'));
    data.collection.source.path = "javascript:alert(1)";
    assert.ok(!render(data, options).includes('href="javascript:'));
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});
