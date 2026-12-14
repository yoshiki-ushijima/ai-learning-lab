/**
 * 概要: 管理用ケースJSONを日本語4項目のHTML・CSVへ変換する。
 * How: 同梱テンプレートへ値をエスケープして差し込み、入力JSONを保持する。
 */
const fs = require("node:fs");
const path = require("node:path");
const { checkCases, describeViolation } = require("./case-status-vocabulary.cjs");
const [inputPath, htmlPath, csvPath] = process.argv.slice(2);
if (!inputPath || !htmlPath)
  throw new Error(
    "使い方: node render-test-cases.cjs 入力JSON 出力HTML [出力CSV]",
  );
// 絶対パス表記に加え、既存ファイルの実体を照合して別名での上書きを防ぐ。
const sameFilePath = (left, right) => {
  const normalize = (value) => {
    let ancestor = path.resolve(value);
    const missing = [];
    for (;;) {
      try {
        const resolved = path.join(
          fs.realpathSync.native(ancestor),
          ...missing,
        );
        return process.platform === "win32" ? resolved.toLowerCase() : resolved;
      } catch (error) {
        const parent = path.dirname(ancestor);
        if (!["ENOENT", "ENOTDIR"].includes(error.code) || parent === ancestor)
          throw error;
        missing.unshift(path.basename(ancestor));
        ancestor = parent;
      }
    }
  };
  if (normalize(left) === normalize(right)) return true;
  try {
    const leftStat = fs.statSync(left, { bigint: true });
    const rightStat = fs.statSync(right, { bigint: true });
    return leftStat.dev === rightStat.dev && leftStat.ino === rightStat.ino;
  } catch (error) {
    if (error.code === "ENOENT" || error.code === "ENOTDIR") return false;
    throw error;
  }
};
if ([htmlPath, csvPath].filter(Boolean).some((p) => sameFilePath(p, inputPath)))
  throw new Error("入力JSONと出力先は別パスにしてください。");
if (csvPath && sameFilePath(htmlPath, csvPath))
  throw new Error("HTMLとCSVは別の出力先にしてください。");
const data = JSON.parse(fs.readFileSync(inputPath, "utf8"));
if (!Array.isArray(data.cases) || !data.cases.length)
  throw new Error("casesにケースを指定してください。");
// 合意・実行・判定・対象の状態は語彙で固定し、自由記述での揺れを生成前に止める。
const statusViolations = checkCases(data);
if (statusViolations.length)
  throw new Error(statusViolations.map(describeViolation).join("\n"));
// 資料の書式に使うTAB/改行は維持し、それ以外の制御文字を表示用に可視化する。
const visibleControls = (value) =>
  String(value ?? "").replace(
    /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f-\u009f]/g,
    (character) =>
      "\\u" + character.charCodeAt(0).toString(16).padStart(4, "0"),
  );
const escape = (value) =>
  visibleControls(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;")
    .replaceAll("{", "&#123;")
    .replaceAll("}", "&#125;");
const asText = (value) =>
  Array.isArray(value)
    ? value.map(asText).join("、")
    : value && typeof value === "object"
      ? JSON.stringify(value)
      : String(value ?? "");
const paragraph = (label, value) =>
  value && asText(value).trim()
    ? `<p><strong>${escape(label)}：</strong>${escape(asText(value)).replaceAll("\n", "<br>")}</p>`
    : "";
const labels = {
  value: "入力値",
  repeat: "繰り返し回数",
  codePoints: "文字数",
  expected: "期待結果",
  ranges: "文字コード範囲",
  points: "文字コード",
  field: "対象項目",
  body: "本文",
  raw: "送信本文",
  status: "HTTPステータス",
  state: "表示状態",
  width: "画面幅（px）",
  zoom: "拡大率（%）",
  ...(data.presentation?.datasetLabels || {}),
};
const keys = new Set();
for (const c of data.cases) {
  if (
    typeof c.id !== "string" ||
    !/^[A-Za-z][A-Za-z0-9_.:-]*$/.test(c.id) ||
    keys.has(c.id)
  )
    throw new Error("ケースIDが不正または重複しています。");
  keys.add(c.id);
  for (const key of [
    "title",
    "scope",
    "category",
    "precondition",
    "input",
    "steps",
    "expectedResult",
  ])
    if (typeof c[key] !== "string" || !c[key].trim())
      throw new Error(`${c.id}: ${key}を記入してください。`);
}
let template = fs.readFileSync(
  path.join(__dirname, "../assets/test-cases-template.html"),
  "utf8",
);
/** 概要: 同梱の部品テンプレートを取り出し、出力文書から取り除く。 */
function part(name) {
  const pattern = new RegExp(
    `<template id="${name}">([\\s\\S]*?)<\\/template>`,
  );
  const match = template.match(pattern);
  if (!match) throw new Error(`テンプレート部品がありません: ${name}`);
  template = template.replace(pattern, "");
  return match[1];
}
const caseTemplate = part("case-template");
const groupTemplate = part("group-template");
/** 概要: 定義済みの差し込み位置だけを置換する。 */
function fill(source, values) {
  return source.replace(/\{\{([A-Z_]+)\}\}/g, (_, key) => {
    if (!(key in values)) throw new Error(`未定義の差し込み位置: ${key}`);
    return values[key];
  });
}
const groups = new Map();
const csvRows = [];
for (const c of data.cases) {
  const groupName = `${c.scope}／${c.category}`;
  if (!groups.has(groupName)) groups.set(groupName, []);
  const basis = [
    asText(c.acceptanceIds),
    asText(c.designSources),
    asText(c.relatedIssueIds),
    c.basisClassification,
    c.basis,
  ]
    .filter(Boolean)
    .join("\n");
  const expectations = [
    ...new Set(
      [
        c.expectedResult,
        c.expectedApi,
        c.expectedDisplay,
        c.expectedDb,
        c.expectedEffects,
      ].filter((v) => typeof v === "string" && v.trim()),
    ),
  ];
  const dataset = (c.datasets || []).map((d) =>
    d && typeof d === "object" && !Array.isArray(d)
      ? Object.entries(d)
          .map(
            ([key, value]) =>
              `${Object.hasOwn(labels, key) && labels[key] ? labels[key] : "条件（" + key + "）"}：${asText(value)}`,
          )
          .join(" ／ ")
      : asText(d),
  );
  const status = [
    c.agreement && "確認：" + c.agreement,
    c.execution && "実行：" + c.execution,
    c.verdict && "判定：" + c.verdict,
    c.selectionStatus && "対象：" + c.selectionStatus,
  ]
    .filter(Boolean)
    .join(" ／ ");
  const allSame = data.cases.every((other) =>
    ["agreement", "execution", "verdict", "selectionStatus"].every(
      (key) => other[key] === c[key],
    ),
  );
  const important = [
    paragraph(
      "根拠の分類",
      c.basisClassification === "確認が必要" ||
        c.basisClassification === "今回の具体化案"
        ? c.basisClassification
        : "",
    ),
    paragraph(
      "未決事項",
      c.decisionId && !["該当なし", "なし"].includes(c.decisionId)
        ? c.decisionId
        : "",
    ),
    paragraph(
      "対象外・保留の理由",
      c.removalReason && !["該当なし", "なし"].includes(c.removalReason)
        ? c.removalReason
        : "",
    ),
    paragraph(
      "再確認条件",
      /保留|対象外|未決/.test(c.selectionStatus || "")
        ? c.recheckCondition
        : "",
    ),
  ].join("");
  groups.get(groupName).push(
    fill(caseTemplate, {
      CASE_ID: escape(c.id),
      CASE_TITLE: escape(c.title),
      CASE_STATUS:
        !allSame && status
          ? `<span class="status">${escape(status)}</span>`
          : "",
      BASIS: escape(basis).replaceAll("\n", "<br>"),
      FUNCTION_CATEGORY: escape(groupName),
      CONFIRMATION:
        paragraph("確認する結果", expectations.join("\n")) +
        paragraph("前提", c.precondition) +
        important,
      INPUT_ACTION:
        paragraph("入力", c.input) +
        paragraph("操作", c.steps) +
        (dataset.length
          ? "<p><strong>入力の組み合わせ：</strong></p><ul>" +
            dataset.map((d) => "<li>" + escape(d) + "</li>").join("") +
            "</ul>"
          : ""),
    }),
  );
  csvRows.push([
    `${c.id}\n${basis}${status ? "\n" + status : ""}`,
    groupName,
    `確認する結果：${expectations.join("\n")}\n前提：${c.precondition}${c.decisionId && !["該当なし", "なし"].includes(c.decisionId) ? "\n未決事項：" + c.decisionId : ""}${c.removalReason && !["該当なし", "なし"].includes(c.removalReason) ? "\n対象外・保留の理由：" + c.removalReason : ""}${/保留|対象外|未決/.test(c.selectionStatus || "") && c.recheckCondition ? "\n再確認条件：" + c.recheckCondition : ""}`,
    `入力：${c.input}\n操作：${c.steps}${dataset.length ? "\n入力の組み合わせ：\n" + dataset.join("\n") : ""}`,
  ]);
}
const uniform = data.cases.every((c) =>
  ["agreement", "execution", "verdict", "selectionStatus"].every(
    (key) => c[key] === data.cases[0][key],
  ),
);
const commonStatus = uniform
  ? [
      data.cases[0].agreement,
      data.cases[0].execution,
      data.cases[0].verdict,
      data.cases[0].selectionStatus,
    ]
      .filter(Boolean)
      .join("・")
  : "確認・実行・判定の状態は各ケースに表示";
const common =
  paragraph("共通の前提", data.commonPreconditions) +
  paragraph("共通の期待", data.commonExpectations) +
  (data.fixtures || [])
    .map((f) => paragraph(f.id || "試験データ", f.description || f))
    .join("");
let index = 0;
const groupOutput = [],
  navigation = [];
for (const [name, cases] of groups) {
  let id;
  do {
    id = `case-group-${++index}`;
  } while (keys.has(id));
  navigation.push(`<a href="#${id}">${escape(name)}（${cases.length}）</a>`);
  groupOutput.push(
    fill(groupTemplate, {
      GROUP_ID: id,
      GROUP_TITLE: escape(name),
      GROUP_COUNT: String(cases.length),
      CASES: cases.join("\n"),
    }),
  );
}
const html = fill(template, {
  DOCUMENT_TITLE: escape(data.presentation?.documentTitle || "確認ケース"),
  CASE_COUNT: String(data.cases.length),
  STATUS: escape(commonStatus),
  NAVIGATION: navigation.join(""),
  COMMON_CONTENT:
    common || "<p>共通の前提はありません。各ケースを参照してください。</p>",
  CASE_GROUPS: groupOutput.join("\n"),
});
fs.mkdirSync(path.dirname(path.resolve(htmlPath)), { recursive: true });
fs.writeFileSync(htmlPath, html);
if (csvPath) {
  const quote = (value) =>
    '"' + visibleControls(value).replaceAll('"', '""') + '"';
  fs.mkdirSync(path.dirname(path.resolve(csvPath)), { recursive: true });
  fs.writeFileSync(
    csvPath,
    ["ID／根拠", "機能／分類", "確認内容・前提", "具体的入力・操作"]
      .map(quote)
      .join(",") +
      "\n" +
      csvRows.map((r) => r.map(quote).join(",")).join("\n") +
      "\n",
  );
}
console.log(
  `${data.cases.length}件の確認ケースを生成しました。入力JSONは変更していません。`,
);
