#!/usr/bin/env node
"use strict";

// 画面別の事実を固定フォーマットへ表示する。評価や測定は行わない。
const fs = require("node:fs");
const path = require("node:path");
const { safeText } = require("./text-safety.cjs");
const { renderMetrics } = require("./render-project-metrics.cjs");
const { renderTestResults } = require("./render-test-results.cjs");

const coverageFields = [
  "frontend",
  "frontendScreen",
  "frontendSummary",
  "backend",
];
const designFields = [
  "basic",
  "detail",
  "preview",
  "acceptance",
  "cases",
  "casesSource",
];
const recordFields = ["cases", "mutation", "review", "issues"];
const { STATUSES } = require("./report-status-vocabulary.cjs");
const statuses = new Set(STATUSES);
const escapeHtml = (value) =>
  String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");

function object(value, keys, name) {
  if (!value || typeof value !== "object" || Array.isArray(value))
    throw new Error(`${name}: object required`);
  for (const key of Object.keys(value))
    if (!keys.includes(key)) throw new Error(`${name}: unknown key ${key}`);
  for (const key of keys)
    if (!Object.hasOwn(value, key))
      throw new Error(`${name}: missing key ${key}`);
  return value;
}

function text(value, name) {
  if (typeof value !== "string" || !value.trim() || !safeText(value))
    throw new Error(`${name}: unsafe or empty text`);
  return value.trim();
}

function date(value, name) {
  text(value, name);
  if (
    !/^\d{4}-\d{2}-\d{2}$/.test(value) ||
    Number.isNaN(Date.parse(value)) ||
    new Date(value).toISOString().slice(0, 10) !== value
  )
    throw new Error(`${name}: expected a valid YYYY-MM-DD date`);
  return value;
}

function displayDate(value) {
  const [year, month, day] = value.split("-");
  return `${year}年${Number(month)}月${Number(day)}日`;
}

function within(root, target) {
  const rel = path.relative(root, target);
  if (
    !rel ||
    rel === ".." ||
    rel.startsWith(`..${path.sep}`) ||
    path.isAbsolute(rel)
  )
    throw new Error("Path must be inside project root");
}

function linkFor(root, outputDir, value) {
  text(value, "path");
  if (
    path.isAbsolute(value) ||
    /^[a-z][a-z0-9+.-]*:/i.test(value) ||
    value.includes("\\") ||
    value.includes("?") ||
    value.split("#").length > 2
  )
    throw new Error("Path must be project-relative");
  const [name, anchor] = value.split("#");
  if (!name || (anchor !== undefined && (!anchor || /[\s#]/u.test(anchor))))
    throw new Error("Invalid path or anchor");
  const actual = fs.realpathSync(path.resolve(root, name));
  within(root, actual);
  if (!fs.statSync(actual).isFile())
    throw new Error("Link target must be a file");
  const relative = path
    .relative(outputDir, actual)
    .split(path.sep)
    .map(encodeURIComponent)
    .join("/");
  return (
    relative + (anchor === undefined ? "" : `#${encodeURIComponent(anchor)}`)
  );
}

function slot(value, label, context, css = "") {
  if (value === null) return `${escapeHtml(label)}：未確認`;
  if (typeof value === "string")
    return `<a${css} href="${escapeHtml(linkFor(context.root, context.outputDir, value))}">${escapeHtml(label)}</a>`;
  if (!value || typeof value !== "object" || Array.isArray(value))
    throw new Error(`${label}: invalid entry`);
  if (Object.hasOwn(value, "path")) {
    for (const key of Object.keys(value))
      if (!["path", "note"].includes(key))
        throw new Error(`${label}: unknown entry key`);
    const note = Object.hasOwn(value, "note")
      ? ` — ${escapeHtml(text(value.note, `${label}.note`))}`
      : "";
    return `<a${css} href="${escapeHtml(linkFor(context.root, context.outputDir, value.path))}">${escapeHtml(label)}</a>${note}`;
  }
  for (const key of Object.keys(value))
    if (!["status", "reason"].includes(key))
      throw new Error(`${label}: unknown entry key`);
  if (!statuses.has(value.status)) throw new Error(`${label}: invalid status`);
  const reason = Object.hasOwn(value, "reason")
    ? `（${escapeHtml(text(value.reason, `${label}.reason`))}）`
    : "";
  if (value.status === "対象外" && !reason)
    throw new Error(`${label}: 対象外 requires a reason`);
  return `${escapeHtml(label)}：${escapeHtml(value.status)}${reason}`;
}

function render(data, context, template) {
  // Older reports remain readable; their missing result sources are uncollected.
  const testResults = renderTestResults(data.testResults, context, linkFor);
  const { testResults: ignoredResults, ...baseData } = data;
  object(
    baseData,
    [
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
    ],
    "data",
  );
  const name = text(data.screenName, "screenName");
  date(data.collectedDate, "collectedDate");
  if (
    !Array.isArray(data.identifiers) ||
    !Array.isArray(data.images) ||
    !Array.isArray(data.openItems)
  )
    throw new Error("identifiers, images and openItems must be arrays");
  const coverage = object(data.coverage, coverageFields, "coverage");
  const design = object(data.design, designFields, "design");
  const records = object(data.records, recordFields, "records");
  const labels = {
    frontend: "フロントエンドの詳細表示",
    frontendScreen: "画面実装の詳細表示",
    frontendSummary: "フロントエンド集計データ",
    backend: "バックエンドの詳細表示",
    basic: "基本設計",
    detail: "詳細設計",
    preview: "画面プレビュー・操作設計",
    acceptance: "受け入れ条件",
    cases: "確認ケース",
    casesSource: "確認ケースの管理正本",
    caseRecord: "ケース別の確認記録",
    mutation: "変異テストの記録",
    review: "レビュー対応の記録",
    issues: "指摘一覧",
  };
  const card = (value, label, children = []) =>
    `<div class="item"><h3>${slot(value, label, context)}</h3>${children.length ? `<p>${children.map(([entry, childLabel]) => slot(entry, childLabel, context)).join("、")}</p>` : ""}</div>`;
  const images = data.images.map((item, i) => {
    object(item, ["path", "label", "recordedDate"], `images[${i}]`);
    const caption = text(item.label, `images[${i}].label`);
    const recorded =
      item.recordedDate === null
        ? "未確認"
        : date(item.recordedDate, `images[${i}].recordedDate`);
    const link = escapeHtml(
      linkFor(context.root, context.outputDir, item.path),
    );
    return `<figure><a href="${link}"><img src="${link}" alt="${escapeHtml(caption)}" loading="lazy"></a><figcaption>${escapeHtml(caption)}<br>記録日：${escapeHtml(recorded === "未確認" ? recorded : displayDate(recorded))}</figcaption></figure>`;
  });
  const values = {
    TITLE: escapeHtml(name),
    NAME: escapeHtml(name),
    NAV: slot(data.navigation, "品質確認用画面", context),
    IDENTIFIERS: data.identifiers.length
      ? data.identifiers
          .map((id) => `<span>${escapeHtml(text(id, "identifier"))}</span>`)
          .join("")
      : "<span>識別子：未確認</span>",
    DATE: escapeHtml(displayDate(data.collectedDate)),
    FACTS: slot(data.facts, "収集結果を開く", context, ' class="primary"'),
    METRICS: renderMetrics(data.metrics, context, linkFor),
    MUTATION_RESULTS: testResults.mutation,
    PROPERTY_RESULTS: testResults.property,
    COVERAGE: [
      card(coverage.frontend, labels.frontend, [
        [coverage.frontendScreen, labels.frontendScreen],
        [coverage.frontendSummary, labels.frontendSummary],
      ]),
      card(coverage.backend, labels.backend),
    ].join("\n"),
    DESIGN: [
      card(design.basic, labels.basic),
      card(design.detail, labels.detail, [[design.preview, labels.preview]]),
      card(design.acceptance, labels.acceptance),
      card(design.cases, labels.cases, [
        [design.casesSource, labels.casesSource],
      ]),
    ].join("\n"),
    RECORDS: recordFields
      .map(
        (key) =>
          `<li>${slot(records[key], key === "cases" ? labels.caseRecord : labels[key], context)}</li>`,
      )
      .join("\n"),
    IMAGES: images.length ? images.join("\n") : "<p>画面画像：未確認</p>",
    OPEN_ITEMS: data.openItems.length
      ? data.openItems
          .map((item) => `<li>${escapeHtml(text(item, "openItems"))}</li>`)
          .join("\n")
      : "<li>未確認</li>",
  };
  const used = new Set();
  const output = template.replace(/\{\{([A-Z_]+)\}\}/g, (_, key) => {
    if (!Object.hasOwn(values, key))
      throw new Error(`Unknown template slot: ${key}`);
    used.add(key);
    return values[key];
  });
  for (const key of Object.keys(values))
    if (!used.has(key)) throw new Error(`Missing template slot: ${key}`);
  return output;
}

function main() {
  const [input, output, ...extra] = process.argv.slice(2);
  if (!input || !output || extra.length)
    throw new Error(
      "Usage: node render-screen-quality-report.cjs <data.json> <index.html> (run from project root)",
    );
  const root = fs.realpathSync(process.cwd());
  const inputPath = fs.realpathSync(path.resolve(root, input));
  within(root, inputPath);
  const outputDir = fs.realpathSync(path.dirname(path.resolve(root, output)));
  within(root, outputDir);
  const target = path.join(outputDir, path.basename(output));
  const data = JSON.parse(
    fs.readFileSync(inputPath, "utf8").replace(/^\uFEFF/, ""),
  );
  const template = fs.readFileSync(
    path.join(__dirname, "../assets/screen-quality-report-template.html"),
    "utf8",
  );
  const html = render(data, { root, outputDir }, template);
  try {
    fs.writeFileSync(target, html, { encoding: "utf8", flag: "wx" });
    console.log("Created: " + path.relative(root, target));
  } catch (error) {
    if (
      error.code !== "EEXIST" ||
      !fs.lstatSync(target).isFile() ||
      fs.readFileSync(target, "utf8") !== html
    )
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
module.exports = { render, linkFor };
