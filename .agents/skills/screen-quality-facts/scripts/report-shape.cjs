/**
 * 概要: 品質確認用データの必須項目と参照を検査する。
 * How: report-format.mdの規則のうち、生成前に機械で判定できる形だけを検査する。
 * What: 必須キーの欠落、表示名・識別子・日付の書式、参照の型を違反として返す。
 */

const REQUIRED_KEYS = [
  "screenName",
  "identifiers",
  "collectedDate",
  "navigation",
  "facts",
  "metrics",
  "coverage",
  "design",
  "records",
  "images",
  "openItems",
  "testResults",
];
const GROUP_KEYS = {
  coverage: ["frontend", "frontendScreen", "frontendSummary", "backend"],
  design: ["basic", "detail", "preview", "acceptance", "cases", "casesSource"],
  records: ["cases", "mutation", "review", "issues"],
};
const TEST_RESULT_KEYS = { mutation: ["frontend", "backend"], property: ["frontend", "backend"] };
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

/** 概要: 参照として許す形かを判定する。How: 文字列のパス、path+note、status+reasonのいずれかとする。 */
function isReference(value) {
  if (value === null) return true;
  if (typeof value === "string") return Boolean(value.trim());
  if (!value || typeof value !== "object" || Array.isArray(value)) return false;
  if ("status" in value) return true;
  return typeof value.path === "string" && Boolean(value.path.trim());
}

/**
 * 概要: データ全体の必須項目と参照形式を検査する。
 * How: 固定のキー構成を確認し、参照の型と日付の書式を照合する。
 * What: 違反の一覧を返す。空配列なら違反なし。
 */
function checkReportShape(data) {
  const violations = [];
  const push = (key, value, allowed) => violations.push({ key, value, allowed });
  if (!data || typeof data !== "object" || Array.isArray(data)) {
    push("data", data, ["オブジェクト"]);
    return violations;
  }
  for (const key of REQUIRED_KEYS) {
    if (!Object.hasOwn(data, key)) push(key, undefined, ["キーの存在"]);
  }
  for (const key of Object.keys(data)) {
    if (!REQUIRED_KEYS.includes(key)) push(key, `#${key}`, ["定義済みのキー"]);
  }
  // ひな形は空のまま配布するため、空文字は「未記入のテンプレート」として許し、型だけを確認する。
  if (Object.hasOwn(data, "screenName") && typeof data.screenName !== "string") {
    push("screenName", data.screenName, ["画面名の文字列"]);
  }
  if (Object.hasOwn(data, "collectedDate") && !(typeof data.collectedDate === "string" && (DATE_PATTERN.test(data.collectedDate) || data.collectedDate === ""))) {
    push("collectedDate", data.collectedDate, ["YYYY-MM-DD"]);
  }
  for (const key of ["identifiers", "images", "openItems"]) {
    if (Object.hasOwn(data, key) && !Array.isArray(data[key])) push(key, data[key], ["配列"]);
  }
  for (const [group, keys] of Object.entries(GROUP_KEYS)) {
    const value = data[group];
    if (value === undefined) continue;
    if (!value || typeof value !== "object" || Array.isArray(value)) {
      push(group, value, ["オブジェクト"]);
      continue;
    }
    for (const key of keys) {
      if (!Object.hasOwn(value, key)) push(`${group}.${key}`, undefined, ["キーの存在"]);
    }
    for (const [key, entry] of Object.entries(value)) {
      if (!keys.includes(key)) {
        push(`${group}.${key}`, `#${key}`, ["定義済みのキー"]);
      } else if (!isReference(entry)) {
        push(`${group}.${key}`, entry, ["パス文字列", "path と note", "status と reason", "null"]);
      }
    }
  }
  const testResults = data.testResults;
  if (testResults !== undefined) {
    if (!testResults || typeof testResults !== "object" || Array.isArray(testResults)) {
      push("testResults", testResults, ["オブジェクト"]);
    } else {
      for (const [group, keys] of Object.entries(TEST_RESULT_KEYS)) {
        const value = testResults[group];
        if (!value || typeof value !== "object" || Array.isArray(value)) {
          push(`testResults.${group}`, value, ["オブジェクト"]);
          continue;
        }
        for (const key of keys) {
          if (!Object.hasOwn(value, key)) push(`testResults.${group}.${key}`, undefined, ["キーの存在"]);
        }
      }
    }
  }
  return violations;
}

/** 概要: 違反を1行のメッセージへ整形する。How: 位置・期待を示す。 */
function describeViolation(violation) {
  return `${violation.key} は ${violation.allowed.join(" / ")} である必要があります。`;
}

module.exports = { REQUIRED_KEYS, GROUP_KEYS, TEST_RESULT_KEYS, checkReportShape, describeViolation };
