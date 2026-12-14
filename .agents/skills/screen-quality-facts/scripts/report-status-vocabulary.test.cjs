/**
 * 概要: 品質確認用データの状態語彙検査を確認する。
 * What: 4つの状態は通し、語彙外・理由のない対象外・型不正は違反として返すことを検証する。
 */
const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  STATUSES,
  isStatusEntry,
  checkStatusEntry,
  checkReportData,
  describeViolation,
} = require("./report-status-vocabulary.cjs");

test("accepts every defined status", () => {
  for (const status of STATUSES) {
    const entry = { status, reason: status === "対象外" ? "対象外の理由" : undefined };
    assert.deepEqual(checkStatusEntry(entry, "coverage.frontend"), [], status);
  }
});

test("requires a reason only for out of scope entries", () => {
  const [violation] = checkStatusEntry({ status: "対象外" }, "coverage.backend");
  assert.equal(violation.key, "reason");
  assert.deepEqual(checkStatusEntry({ status: "対象外", reason: "  " }, "x").length, 1);
  assert.deepEqual(checkStatusEntry({ status: "未収集" }, "x"), []);
});

test("rejects a status outside the vocabulary", () => {
  const [violation] = checkStatusEntry({ status: "未対応" }, "records.issues");
  assert.equal(violation.value, "未対応");
  assert.deepEqual(violation.allowed, STATUSES);
});

test("finds status entries at any depth and keeps their paths", () => {
  const violations = checkReportData({
    screenName: "ログイン",
    coverage: { frontend: { status: "未実施" }, backend: { status: "未確認" } },
    testResults: {
      mutation: { frontend: { status: "対象外" }, backend: null },
      property: { frontend: { status: "済" }, backend: { status: "未実施" } },
    },
    images: [{ path: "a.png", label: "初期表示", recordedDate: null }],
  });
  assert.deepEqual(
    violations.map((violation) => violation.label),
    ["testResults.mutation.frontend", "testResults.property.frontend"],
  );
  assert.deepEqual(
    violations.map((violation) => violation.key),
    ["reason", "status"],
  );
});

test("ignores ordinary objects and arrays without status entries", () => {
  assert.deepEqual(
    checkReportData({ identifiers: ["SCR-01"], openItems: [], design: { basic: "docs/a.md" } }),
    [],
  );
  assert.deepEqual(checkReportData(null), []);
});

test("recognises status entries only by their status key", () => {
  assert.equal(isStatusEntry({ status: "未実施" }), true);
  assert.equal(isStatusEntry({ path: "a.md" }), false);
  assert.equal(isStatusEntry([{ status: "未実施" }]), false);
  assert.equal(isStatusEntry(null), false);
});

test("describes a violation with its path, value and expected vocabulary", () => {
  const [violation] = checkStatusEntry({ status: "未対応" }, "records.cases");
  const message = describeViolation(violation);
  assert.ok(message.startsWith("records.cases: status=\"未対応\""));
  assert.ok(message.includes("未収集"));
});
