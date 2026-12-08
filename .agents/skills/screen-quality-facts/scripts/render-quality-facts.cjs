/**
 * 概要: 収集済みの事実JSONを静的HTMLへ表示する。
 * How: 許可した属性をそのままエスケープし、既存ファイルを上書きしない。
 */
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const { safeValue } = require("./text-safety.cjs");

const FIELDS = [
  "id",
  "title",
  "scope",
  "designSources",
  "acceptanceIds",
  "testImplementationId",
  "resultEvidence",
  "agreement",
  "execution",
  "verdict",
  "selectionStatus",
];
const VERIFICATION_FIELDS = ["work", "feature", "completedAt", "sourceState"];
const RESULT_FIELDS = [
  "tests",
  "failures",
  "errors",
  "skipped",
  "failed",
  "passed",
  "selection",
  "report",
  "screenshots",
];
const RESULT_POINTERS = ["/normal/backend", "/normal/frontend", "/normal/e2e"];
const LOGIN_FIELDS = {
  "/backend": ["tests", "failures", "errors", "skipped", "pmd", "spotbugs"],
  "/backend/coverage": [
    "instruction",
    "branch",
    "line",
    "complexity",
    "method",
    "class",
  ],
  "/frontend": ["tests", "failures", "errors", "skipped"],
  "/frontend/coverage/lines": ["total", "covered", "skipped", "pct"],
  "/frontend/coverage/statements": ["total", "covered", "skipped", "pct"],
  "/frontend/coverage/functions": ["total", "covered", "skipped", "pct"],
  "/frontend/coverage/branches": ["total", "covered", "skipped", "pct"],
  "/frontend/coverage/branchesTrue": ["total", "covered", "skipped", "pct"],
  "/browser": [
    "tests",
    "states",
    "widths",
    "zooms",
    "independentMockPixelDifference",
  ],
};

function string(value, name) {
  if (typeof value !== "string" || !value.trim()) {
    throw new Error(`${name} は空でない文字列を指定してください。`);
  }
}

function validateFields(fields, missingFields, names, excludedFields = []) {
  if (!fields || typeof fields !== "object" || Array.isArray(fields))
    throw new Error("fieldsが不正です。");
  if (
    !Array.isArray(missingFields) ||
    new Set(missingFields).size !== missingFields.length
  )
    throw new Error("missingFieldsが不正です。");
  for (const key of Object.keys(fields))
    if (!names.includes(key)) throw new Error(`未対応のフィールド: ${key}`);
  for (const key of missingFields)
    if (!names.includes(key) || Object.hasOwn(fields, key))
      throw new Error(`欠落フィールドが不正です: ${key}`);
  if (
    !Array.isArray(excludedFields) ||
    new Set(excludedFields).size !== excludedFields.length
  )
    throw new Error("excludedFieldsが不正です。");
  for (const key of excludedFields)
    if (
      !names.includes(key) ||
      Object.hasOwn(fields, key) ||
      missingFields.includes(key)
    )
      throw new Error(`除外フィールドが不正です: ${key}`);
  for (const key of names)
    if (
      !Object.hasOwn(fields, key) &&
      !missingFields.includes(key) &&
      !excludedFields.includes(key)
    )
      throw new Error(`フィールドの欠落状態がありません: ${key}`);
}

function validateSource(source) {
  if (!source || typeof source !== "object" || Array.isArray(source))
    throw new Error("収集元がありません。");
  string(source.path, "source.path");
  if (
    typeof source.sha256 !== "string" ||
    !/^[a-f0-9]{64}$/.test(source.sha256)
  )
    throw new Error("収集元のSHA-256が不正です。");
}

function validate(data) {
  if (!data || typeof data !== "object" || Array.isArray(data))
    throw new Error("入力はJSONオブジェクトにしてください。");
  if (data.schemaVersion !== "screen-quality-facts/1")
    throw new Error("未対応のschemaVersionです。");
  const collection = data.collection;
  if (
    !collection ||
    typeof collection !== "object" ||
    Array.isArray(collection)
  )
    throw new Error("collectionがありません。");
  for (const field of [
    "collectedAt",
    "requestedScreen",
    "scopeNotice",
    "omissionsNotice",
  ])
    string(collection[field], `collection.${field}`);
  validateSource(collection.source);
  const workspace = collection.workspace;
  if (!workspace || typeof workspace !== "object" || Array.isArray(workspace))
    throw new Error("収集時の作業ツリー情報がありません。");
  string(workspace.description, "collection.workspace.description");
  if (
    workspace.commit !== null &&
    (typeof workspace.commit !== "string" ||
      !/^[a-f0-9]{40,64}$/.test(workspace.commit))
  )
    throw new Error("収集時のコミット情報が不正です。");
  if (workspace.dirty !== null && typeof workspace.dirty !== "boolean")
    throw new Error("収集時の変更状態が不正です。");
  if (!Array.isArray(data.cases))
    throw new Error("casesが配列ではありません。");
  const pointers = new Set();
  for (const item of data.cases) {
    if (!item || typeof item !== "object" || Array.isArray(item))
      throw new Error("ケースがオブジェクトではありません。");
    if (
      typeof item.pointer !== "string" ||
      !/^\/cases\/(0|[1-9][0-9]*)$/.test(item.pointer) ||
      pointers.has(item.pointer)
    )
      throw new Error("ケースの出典ポインターが不正または重複しています。");
    pointers.add(item.pointer);
    validateFields(
      item.fields,
      item.missingFields,
      FIELDS,
      item.excludedFields,
    );
  }
  if (Object.hasOwn(data, "verification")) {
    const v = data.verification;
    if (!v || typeof v !== "object" || Array.isArray(v))
      throw new Error("verificationが不正です。");
    validateSource(v.source);
    if (Object.hasOwn(v, "format") && v.format !== "login-work-126")
      throw new Error("未対応の検証結果形式です。");
    const login = v.format === "login-work-126";
    const definitions = login
      ? LOGIN_FIELDS
      : Object.fromEntries(
          RESULT_POINTERS.map((pointer) => [pointer, RESULT_FIELDS]),
        );
    validateFields(
      v.fields,
      v.missingFields,
      login ? ["work", "recordedAt"] : VERIFICATION_FIELDS,
      v.excludedFields,
    );
    if (
      login &&
      (v.fields.work !== "WORK-126" ||
        typeof v.fields.recordedAt !== "string" ||
        !v.fields.recordedAt.trim())
    )
      throw new Error("WORK-126の記録情報が不正です。");
    if (
      !Array.isArray(v.records) ||
      v.records.length !== Object.keys(definitions).length
    )
      throw new Error("検証結果の対象が不正です。");
    const found = new Set();
    for (const item of v.records) {
      if (
        !item ||
        !Object.hasOwn(definitions, item.pointer) ||
        found.has(item.pointer)
      )
        throw new Error("検証結果の出典が不正または重複しています。");
      found.add(item.pointer);
      validateFields(
        item.fields,
        item.missingFields,
        definitions[item.pointer],
        item.excludedFields,
      );
      if (
        login &&
        Object.values(item.fields).some(
          (value) =>
            !(
              value === null ||
              (typeof value === "number" && Number.isFinite(value)) ||
              (Array.isArray(value) &&
                value.every((n) => typeof n === "number" && Number.isFinite(n)))
            ),
        )
      )
        throw new Error("検証値の型が不正です。");
      if (
        Object.hasOwn(item, "status") &&
        (item.status !== "未確認" || Object.keys(item.fields).length !== 0)
      )
        throw new Error("検証結果の状態が不正です。");
    }
  }
}

const escape = (value) =>
  String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");

function fieldRows(fields, names, excludedFields = [], pointer = "") {
  return names
    .map((field) => {
      const excluded =
        excludedFields.includes(field) ||
        (Object.hasOwn(fields, field) && !safeValue(fields[field]));
      const value = excluded
        ? `安全上非掲載（認証値・入力本文を含む可能性、または判定できない形式）。出典: ${pointer}/${field}`
        : Object.hasOwn(fields, field)
          ? JSON.stringify(fields[field], null, 2)
          : "出典に属性なし";
      return `<tr><th scope="row">${escape(field)}</th><td><pre>${escape(value)}</pre></td></tr>`;
    })
    .join("");
}

function sourceDisplay(source, options, showStatus = true) {
  const label = `<code>${escape(source.path)}</code>`;
  const unchecked =
    label + (showStatus ? "（HTML生成時の出典状態: 未確認）" : "");
  if (!options?.root || !options?.output) return unchecked;
  try {
    if (
      path.isAbsolute(source.path) ||
      source.path.includes("\\") ||
      source.path.includes(":")
    )
      return unchecked;
    const parts = source.path.split("/");
    if (parts.some((part) => !part || part === "." || part === ".."))
      return unchecked;
    const root = fs.realpathSync(options.root);
    const actual = fs.realpathSync(path.resolve(root, source.path));
    const fromRoot = path.relative(root, actual);
    if (
      !fromRoot ||
      fromRoot === ".." ||
      fromRoot.startsWith(`..${path.sep}`) ||
      path.isAbsolute(fromRoot) ||
      !fs.statSync(actual).isFile()
    )
      return unchecked;
    const parent = fs.realpathSync(path.dirname(path.resolve(options.output)));
    const relative = path
      .relative(parent, actual)
      .split(path.sep)
      .map(encodeURIComponent)
      .join("/");
    const hash = crypto
      .createHash("sha256")
      .update(fs.readFileSync(actual))
      .digest("hex");
    const state =
      hash === source.sha256
        ? "収集時のSHA-256と一致"
        : "収集時のSHA-256と不一致";
    return `<a href="${escape(relative)}">${label}</a>${showStatus ? `（HTML生成時の出典状態: ${state}）` : ""}`;
  } catch (error) {
    if (showStatus && error.code === "ENOENT")
      return label + "（HTML生成時の出典状態: 存在しない）";
    return unchecked;
  }
}

function render(data, options) {
  validate(data);
  const c = data.collection;
  const caseSource = sourceDisplay(c.source, options);
  const caseSourceShort = sourceDisplay(c.source, options, false);
  const cases = data.cases
    .map((item) => {
      const rows = fieldRows(
        item.fields,
        FIELDS,
        item.excludedFields,
        item.pointer,
      );
      const id =
        typeof item.fields.id === "string" &&
        item.fields.id &&
        safeValue(item.fields.id)
          ? item.fields.id
          : item.pointer;
      const title =
        typeof item.fields.title === "string" &&
        item.fields.title &&
        safeValue(item.fields.title)
          ? item.fields.title
          : item.excludedFields?.includes("title") ||
              (Object.hasOwn(item.fields, "title") &&
                !safeValue(item.fields.title))
            ? "名称は安全上非掲載"
            : "名称は出典に属性なし";
      return `<details><summary>${escape(id)} — ${escape(title)}</summary><p>出典: ${caseSourceShort} ${escape(item.pointer)}</p><table><tbody>${rows}</tbody></table></details>`;
    })
    .join("\n");
  let verification = "<p>機能別の検証結果JSONは指定されていません。</p>";
  if (data.verification) {
    const v = data.verification;
    const login = v.format === "login-work-126";
    const metaFields = login ? ["work", "recordedAt"] : VERIFICATION_FIELDS;
    verification =
      `<p>機能単位の記録です。指定画面への対応は未確認です。記録日時は出典の日時であり、今回の測定日時ではありません。数値の単位・対象・分母は出典に明記された範囲で確認してください。記録のない項目は未確認です。</p><p>出典: ${sourceDisplay(v.source, options)} SHA-256: <code>${escape(v.source.sha256)}</code></p><table><tbody>${fieldRows(v.fields, metaFields, v.excludedFields)}</tbody></table>` +
      v.records
        .map(
          (item) =>
            `<section><h3>${escape(item.pointer)}</h3>${item.status ? `<p>${escape(item.status)}</p>` : ""}<table><tbody>${fieldRows(item.fields, login ? LOGIN_FIELDS[item.pointer] : RESULT_FIELDS, item.excludedFields, item.pointer)}</tbody></table></section>`,
        )
        .join("");
  }
  return `<!doctype html>
<html lang="ja"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>画面の品質確認用資料</title><style>body{font:16px/1.6 system-ui,sans-serif;color:#202b38;max-width:1100px;margin:2rem auto;padding:0 1rem;overflow-wrap:anywhere}table{border-collapse:collapse;width:100%;table-layout:fixed}th,td{border:1px solid #bbc4ce;padding:.5rem;vertical-align:top;text-align:left}th{width:14rem;background:#f1f5f8}pre{white-space:pre-wrap;overflow-wrap:anywhere;margin:0;font:inherit}section{margin:2rem 0}details{border:1px solid #bbc4ce;margin:.4rem 0;padding:.5rem}summary{cursor:pointer;font-weight:600}code{overflow-wrap:anywhere}@media(max-width:600px){table,tbody,tr,th,td{display:block;box-sizing:border-box;width:100%}th{width:100%}td{border-top:0}tr+tr th{border-top:0}dd{margin-left:1rem}}</style></head><body>
<h1>画面の品質確認用資料</h1>
<p>事実の収集資料です。品質の良否、総合評価、承認やリリース可否を示しません。</p>
<h2>収集条件</h2><dl><dt>指定画面</dt><dd>${escape(c.requestedScreen)}</dd><dt>収集日時</dt><dd>${escape(c.collectedAt)}</dd><dt>作業ツリー</dt><dd>${escape(c.workspace.description)} コミット: <code>${escape(c.workspace.commit === null ? "未確認" : c.workspace.commit)}</code> / 未コミット変更: ${escape(c.workspace.dirty === null ? "未確認" : String(c.workspace.dirty))}</dd><dt>対象範囲</dt><dd>${escape(c.scopeNotice)}</dd><dt>出典</dt><dd>${caseSource}</dd><dt>出典のSHA-256</dt><dd><code>${escape(c.source.sha256)}</code></dd></dl>
<p>${escape(c.omissionsNotice)}</p><p>認証値や入力本文の検出には漏れがあります。共有前に人が内容を確認してください。安全上非掲載とした属性は出典とJSONポインターを示します。</p><p>この資料は指定されたJSONの限定された属性を表示します。設計・画面画像等の収集や、新たなテストの実行はこの出力からは確認できません。各属性に含まれる記録は、その出典の記録時点のものです。出典状態はHTML生成時に確認した値で、その後に変更される可能性があります。</p>
<h2>ケースの記録</h2><p>出典のケース数: ${data.cases.length}</p>
${cases || "<p>収集されたケースはありません。</p>"}
<h2>機能別の検証結果</h2>${verification}
</body></html>\n`;
}

function main() {
  const [input, output, ...extra] = process.argv.slice(2);
  if (!input || !output || extra.length)
    throw new Error(
      "使い方: node render-quality-facts.cjs <収集JSON> <新規HTML>",
    );
  const data = JSON.parse(fs.readFileSync(input, "utf8"));
  const html = render(data, { root: process.cwd(), output });
  try {
    fs.writeFileSync(output, html, { encoding: "utf8", flag: "wx" });
  } catch (error) {
    if (error.code !== "EEXIST" || fs.readFileSync(output, "utf8") !== html)
      throw error;
    console.log("既存HTMLが生成内容と一致するため再利用しました。");
  }
}

if (require.main === module) {
  try {
    main();
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
module.exports = { FIELDS, render };
