/**
 * 概要: Skillが扱う管理用JSONの必須項目と状態語彙を検査する共通の入口。
 * How: --kind=case は確認ケースJSON、--kind=report は品質確認用データJSONとして検査する。
 * What: 違反があれば1行ずつ表示して終了コード1を返す。
 */
const fs = require("node:fs");
const path = require("node:path");

const sibling = (name) => path.join(__dirname, name);
const caseScripts = path.join(__dirname, "../../pre-implementation/scripts");
const statusRules = require(sibling("report-status-vocabulary.cjs"));
const reportShape = require(sibling("report-shape.cjs"));

/** 概要: 確認ケースJSONとして検査する。How: 生成スクリプトと同じ必須項目・語彙を使う。 */
function checkCases(document) {
  const shape = require(path.join(caseScripts, "case-shape.cjs"));
  const statuses = require(path.join(caseScripts, "case-status-vocabulary.cjs"));
  return [
    ...shape.checkCaseShape(document?.cases).map(shape.describeViolation),
    ...statuses.checkCases(document).map(statuses.describeViolation),
  ];
}

/** 概要: 品質確認用データJSONとして検査する。How: 形と状態の2つの規則を順に適用する。 */
function checkReport(document) {
  return [
    ...reportShape.checkReportShape(document).map(reportShape.describeViolation),
    ...statusRules.checkReportData(document).map(statusRules.describeViolation),
  ];
}

const [kindFlag, inputPath] = process.argv.slice(2);
const kind = String(kindFlag || "").replace(/^--kind=/, "");
if (!["case", "report"].includes(kind) || !inputPath)
  throw new Error("使い方: node check-skill-data.cjs --kind=case|report 入力JSON");

const data = JSON.parse(fs.readFileSync(inputPath, "utf8"));
const messages = kind === "case" ? checkCases(data) : checkReport(data);
if (!messages.length) {
  console.log("必須項目と状態語彙の違反はありません。");
  process.exit(0);
}
for (const message of messages) console.log(message);
process.exit(1);
