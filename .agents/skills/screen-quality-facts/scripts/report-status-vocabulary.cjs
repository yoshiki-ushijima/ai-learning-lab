/**
 * 概要: 品質確認用データJSONの状態語彙を検査する。
 * How: report-format.mdの規則のうち、機械で判定できる状態と理由の対応だけを検査する。
 * What: 語彙外の状態と、理由のない「対象外」を違反として返す。
 */

const STATUSES = ["未確認", "未収集", "未実施", "対象外"];

/** 概要: 状態と理由を持つ記述かどうかを判定する。How: statusキーを持つオブジェクトを対象とする。 */
function isStatusEntry(value) {
  return Boolean(value) && typeof value === "object" && !Array.isArray(value) && "status" in value;
}

/**
 * 概要: 1つの状態記述を検査する。
 * How: 状態は語彙との完全一致を要求し、「対象外」は理由の記入を要求する。
 * What: 違反の一覧を返す。空配列なら違反なし。
 */
function checkStatusEntry(entry, label) {
  const violations = [];
  if (!STATUSES.includes(entry.status)) {
    violations.push({ label, key: "status", value: entry.status, allowed: STATUSES.slice() });
  }
  const reason = typeof entry.reason === "string" ? entry.reason.trim() : "";
  if (entry.status === "対象外" && !reason) {
    violations.push({ label, key: "reason", value: entry.reason, allowed: ["理由の記入"] });
  }
  return violations;
}

/**
 * 概要: データ全体を走査して状態記述を検査する。
 * How: 入れ子のオブジェクトと配列を再帰的にたどり、ラベルへキー経路を付ける。
 * What: 違反の一覧を返す。空配列なら違反なし。
 */
function checkReportData(data) {
  const violations = [];
  const walk = (value, label) => {
    if (Array.isArray(value)) {
      value.forEach((item, index) => walk(item, `${label}[${index}]`));
      return;
    }
    if (!value || typeof value !== "object") return;
    if (isStatusEntry(value)) {
      violations.push(...checkStatusEntry(value, label));
      return;
    }
    for (const [key, child] of Object.entries(value)) {
      walk(child, label ? `${label}.${key}` : key);
    }
  };
  walk(data, "");
  return violations;
}

/** 概要: 違反を1行のメッセージへ整形する。How: 位置・項目・値・期待を示す。 */
function describeViolation(violation) {
  return `${violation.label}: ${violation.key}="${violation.value}" は ${violation.allowed.join(" / ")} のいずれかである必要があります。`;
}

module.exports = { STATUSES, isStatusEntry, checkStatusEntry, checkReportData, describeViolation };
