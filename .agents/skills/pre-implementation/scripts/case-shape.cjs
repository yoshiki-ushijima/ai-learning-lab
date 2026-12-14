/**
 * 概要: 確認ケースJSONの必須項目と参照形式を検査する。
 * How: 生成スクリプトと同じ必須項目・ID規則をここに集約し、生成前に照合する。
 * What: 未記入の必須項目、不正または重複したID、配列でないID参照を違反として返す。
 */

// 生成スクリプトが本文へ差し込むため、空だと出力が欠ける項目。
const REQUIRED_TEXT = [
  "title",
  "scope",
  "category",
  "precondition",
  "input",
  "steps",
  "expectedResult",
];
const ID_PATTERN = /^[A-Za-z][A-Za-z0-9_.:-]*$/;
const ID_LIST = ["designSources", "acceptanceIds", "relatedIssueIds", "viewpointIds"];

/**
 * 概要: ケース配列の必須項目・ID・参照を検査する。
 * How: 1件ずつ順に確認し、違反を集めて返す。
 * What: 違反の一覧を返す。空配列なら違反なし。
 */
function checkCaseShape(cases) {
  if (!Array.isArray(cases) || !cases.length) {
    return [{ id: null, key: "cases", value: cases, allowed: ["1件以上のケース"] }];
  }
  const violations = [];
  const seen = new Set();
  for (const caseEntry of cases) {
    const id = caseEntry?.id;
    if (typeof id !== "string" || !ID_PATTERN.test(id) || seen.has(id)) {
      violations.push({ id: String(id), key: "id", value: id, allowed: ["一意のID（英字で開始）"] });
      continue;
    }
    seen.add(id);
    for (const key of REQUIRED_TEXT) {
      const value = caseEntry[key];
      if (typeof value !== "string" || !value.trim()) {
        violations.push({ id, key, value, allowed: ["記入済みの文字列"] });
      }
    }
    for (const key of ID_LIST) {
      const value = caseEntry[key];
      if (value === undefined) continue;
      if (!Array.isArray(value) || value.some((item) => typeof item !== "string")) {
        violations.push({ id, key, value, allowed: ["文字列の配列"] });
      }
    }
  }
  return violations;
}

/** 概要: 違反を1行のメッセージへ整形する。How: ケースID・項目・期待を示す。 */
function describeViolation(violation) {
  const where = violation.id ? `${violation.id}: ` : "";
  return `${where}${violation.key} は ${violation.allowed.join(" / ")} である必要があります。`;
}

module.exports = { REQUIRED_TEXT, ID_PATTERN, ID_LIST, checkCaseShape, describeViolation };
