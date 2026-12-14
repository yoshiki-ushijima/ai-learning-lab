/**
 * 概要: 品質確認用データの必須項目と参照形式の検査を確認する。
 * What: ひな形は違反なし、キー欠落・未知キー・参照型の誤り・日付書式の誤りは違反とする。
 */
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { checkReportShape, describeViolation } = require("./report-shape.cjs");

/** 概要: 同梱ひな形を読み、必要な項目だけ上書きしたデータを作る。 */
function template(overrides) {
  const data = JSON.parse(
    fs.readFileSync(path.join(__dirname, "../assets/screen-quality-report-data.template.json"), "utf8"),
  );
  return { ...data, ...overrides };
}

test("accepts the shipped template as is", () => {
  assert.deepEqual(checkReportShape(template()), []);
});

test("accepts a filled document with paths, notes and statuses", () => {
  const data = template({
    screenName: "ログイン",
    identifiers: ["SCR-01"],
    collectedDate: "2026-01-05",
    coverage: {
      frontend: "frontend/src/a.tsx",
      frontendScreen: { path: "docs/a.md#sec", note: "対象範囲" },
      frontendSummary: null,
      backend: { status: "未収集", reason: "対象外のため" },
    },
    images: [{ path: "docs/a.png", label: "初期表示", recordedDate: null }],
  });
  assert.deepEqual(checkReportShape(data), []);
});

test("reports a missing required key", () => {
  const data = template();
  delete data.openItems;
  assert.deepEqual(
    checkReportShape(data).map((violation) => violation.key),
    ["openItems"],
  );
});

test("reports an unknown key instead of ignoring it", () => {
  const violations = checkReportShape(template({ extra: true }));
  assert.equal(violations.length, 1);
  assert.equal(violations[0].value, "#extra");
});

test("reports a missing key inside a fixed group", () => {
  const data = template({ records: { cases: null, mutation: null, review: null } });
  assert.deepEqual(
    checkReportShape(data).map((violation) => violation.key),
    ["records.issues"],
  );
});

test("rejects a reference that is not a path, note or status", () => {
  const data = template({ coverage: { frontend: 1, frontendScreen: null, frontendSummary: null, backend: null } });
  assert.deepEqual(
    checkReportShape(data).map((violation) => violation.key),
    ["coverage.frontend"],
  );
});

test("rejects an empty path string", () => {
  const data = template({ design: { basic: "  ", detail: null, preview: null, acceptance: null, cases: null, casesSource: null } });
  assert.deepEqual(
    checkReportShape(data).map((violation) => violation.key),
    ["design.basic"],
  );
});

test("rejects a malformed collected date", () => {
  assert.equal(checkReportShape(template({ collectedDate: "2026/01/05" })).length, 1);
  assert.deepEqual(checkReportShape(template({ collectedDate: "" })), []);
});

test("requires both layers under test results", () => {
  const data = template({ testResults: { mutation: { frontend: null }, property: { frontend: null, backend: null } } });
  assert.deepEqual(
    checkReportShape(data).map((violation) => violation.key),
    ["testResults.mutation.backend"],
  );
});

test("rejects a non-object document", () => {
  assert.equal(checkReportShape(null).length, 1);
  assert.equal(checkReportShape([]).length, 1);
});

test("describes a violation with its expected shape", () => {
  const [violation] = checkReportShape(template({ identifiers: "SCR-01" }));
  assert.ok(describeViolation(violation).startsWith("identifiers は 配列"));
});
