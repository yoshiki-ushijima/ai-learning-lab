/**
 * 概要: 確認ケースの必須項目・ID・参照形式の検査を確認する。
 * What: 記入済みケースは通し、未記入・ID不正・重複・参照形式の誤りは違反とする。
 */
const { test } = require("node:test");
const assert = require("node:assert/strict");
const { REQUIRED_TEXT, checkCaseShape, describeViolation } = require("./case-shape.cjs");

/** 概要: 必須項目を満たすケースを作る。How: 各テストで必要な項目だけ上書きする。 */
function caseEntry(overrides) {
  const base = { id: "C-001" };
  for (const key of REQUIRED_TEXT) base[key] = `${key}の記入内容`;
  return { ...base, ...overrides };
}

test("accepts a fully written case", () => {
  assert.deepEqual(checkCaseShape([caseEntry()]), []);
});

test("reports a missing required field", () => {
  const violations = checkCaseShape([caseEntry({ expectedResult: "  " })]);
  assert.deepEqual(
    violations.map((violation) => violation.key),
    ["expectedResult"],
  );
});

test("rejects an id that is not a leading letter", () => {
  const violations = checkCaseShape([caseEntry({ id: "1-CASE" })]);
  assert.equal(violations[0].key, "id");
});

test("rejects a duplicated id", () => {
  const violations = checkCaseShape([caseEntry(), caseEntry()]);
  assert.equal(violations.length, 1);
  assert.equal(violations[0].key, "id");
});

test("rejects a reference list that is not an array of strings", () => {
  const violations = checkCaseShape([
    caseEntry({ designSources: "docs/a.md" }),
    caseEntry({ id: "C-002", viewpointIds: [1] }),
  ]);
  assert.deepEqual(
    violations.map((violation) => `${violation.id}/${violation.key}`),
    ["C-001/designSources", "C-002/viewpointIds"],
  );
});

test("rejects an empty case list", () => {
  assert.equal(checkCaseShape([]).length, 1);
  assert.equal(checkCaseShape(undefined).length, 1);
});

test("allows omitted optional reference lists", () => {
  const entry = caseEntry();
  delete entry.viewpointIds;
  assert.deepEqual(checkCaseShape([entry]), []);
});

test("describes a violation with its case id and expected shape", () => {
  const [violation] = checkCaseShape([caseEntry({ id: "C-009", steps: "" })]);
  assert.ok(describeViolation(violation).startsWith("C-009: steps"));
});
