/**
 * 概要: 確認ケースの状態語彙検査を確認する。
 * What: 語彙内の値は通し、語彙外・型不正は違反として返すことを検証する。
 */
const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  vocabularies,
  checkCaseStatuses,
  checkCases,
  describeViolation,
} = require("./case-status-vocabulary.cjs");

/** 概要: 全項目が語彙内のケースを作る。How: 各テストで必要な項目だけ上書きする。 */
function caseEntry(overrides) {
  return {
    id: "C-001",
    agreement: "確認待ち",
    execution: "未実行",
    verdict: "未判定",
    selectionStatus: "対象",
    ...overrides,
  };
}

test("accepts every value in each vocabulary", () => {
  for (const [key, allowed] of Object.entries(vocabularies())) {
    for (const value of allowed) {
      assert.deepEqual(checkCaseStatuses(caseEntry({ [key]: value })), []);
    }
  }
});

test("treats empty and missing statuses as not yet recorded", () => {
  assert.deepEqual(
    checkCaseStatuses(
      caseEntry({ agreement: "", execution: undefined, verdict: null }),
    ),
    [],
  );
});

test("reports a value outside the vocabulary with its allowed set", () => {
  const violations = checkCaseStatuses(caseEntry({ agreement: "OK" }));
  assert.equal(violations.length, 1);
  assert.equal(violations[0].id, "C-001");
  assert.equal(violations[0].key, "agreement");
  assert.equal(violations[0].value, "OK");
  assert.deepEqual(violations[0].allowed, vocabularies().agreement);
});

test("rejects a non-string status instead of coercing it", () => {
  const violations = checkCaseStatuses(caseEntry({ verdict: true }));
  assert.equal(violations.length, 1);
  assert.equal(violations[0].key, "verdict");
});

test("reports every violation in a case, not only the first", () => {
  const violations = checkCaseStatuses(
    caseEntry({ agreement: "済", execution: "done", verdict: "OK" }),
  );
  assert.deepEqual(
    violations.map((violation) => violation.key),
    ["agreement", "execution", "verdict"],
  );
});

test("checks every case and keeps the case ids", () => {
  const violations = checkCases({
    cases: [
      caseEntry({ id: "C-001" }),
      caseEntry({ id: "C-002", execution: "済" }),
      caseEntry({ id: "C-003", selectionStatus: "対象" }),
    ],
  });
  assert.deepEqual(
    violations.map((violation) => violation.id),
    ["C-002"],
  );
});

test("treats a document without cases as having no violations", () => {
  assert.deepEqual(checkCases({}), []);
  assert.deepEqual(checkCases(null), []);
});

test("describes a violation with the case id, key, value and vocabulary", () => {
  const [violation] = checkCaseStatuses(caseEntry({ execution: "済" }));
  const message = describeViolation(violation);
  assert.match(message, /^C-001: execution="済"/u);
  assert.ok(message.includes("未実行 / 実行済み"));
});
