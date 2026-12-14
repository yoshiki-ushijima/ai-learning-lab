/**
 * 概要: 確認ケースJSONの状態語彙を検査する。
 * How: テンプレートや手順書に書かれた語彙をここに集約し、生成スクリプトと検査スクリプトから使う。
 * What: 合意・実行・判定・対象の各状態が、定義済みの語彙のいずれかであることを確かめる。
 */

const AGREEMENT = ["確認待ち", "合意済み", "却下", "保留"];
const EXECUTION = ["未実行", "実行済み", "実行中", "対象外"];
const VERDICT = ["未判定", "合格", "不合格", "保留"];
const SELECTION = ["対象", "対象外", "保留", "未決"];

/** 概要: 状態ごとの語彙を返す。How: 検査と文書生成で同じ定義を使う。 */
function vocabularies() {
  return {
    agreement: AGREEMENT,
    execution: EXECUTION,
    verdict: VERDICT,
    selectionStatus: SELECTION,
  };
}

/**
 * 概要: ケース1件の状態語彙を検査する。
 * How: 空文字は未記入として許し、値がある場合は語彙との完全一致を要求する。
 * What: 違反の一覧を返す。空配列なら違反なし。
 */
function checkCaseStatuses(caseEntry) {
  const violations = [];
  const vocabulariesByKey = vocabularies();
  for (const [key, allowed] of Object.entries(vocabulariesByKey)) {
    const value = caseEntry[key];
    if (value === undefined || value === null || value === "") continue;
    if (typeof value !== "string" || !allowed.includes(value)) {
      violations.push({
        id: caseEntry.id,
        key,
        value,
        allowed: allowed.slice(),
      });
    }
  }
  return violations;
}

/**
 * 概要: ケース資料全体の状態語彙を検査する。
 * How: casesの各要素へcheckCaseStatusesを適用し、違反を平坦化する。
 * What: 違反の一覧を返す。空配列なら違反なし。
 */
function checkCases(data) {
  const cases = Array.isArray(data?.cases) ? data.cases : [];
  return cases.flatMap((caseEntry) => checkCaseStatuses(caseEntry));
}

/** 概要: 違反を1行のメッセージへ整形する。How: ケースID・項目・値・語彙を示す。 */
function describeViolation(violation) {
  return `${violation.id}: ${violation.key}="${violation.value}" は語彙にありません（${violation.allowed.join(" / ")}）。`;
}

module.exports = {
  vocabularies,
  checkCaseStatuses,
  checkCases,
  describeViolation,
};
