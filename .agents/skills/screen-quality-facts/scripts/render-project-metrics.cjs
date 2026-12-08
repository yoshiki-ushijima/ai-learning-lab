"use strict";

const fs = require("node:fs");
const path = require("node:path");
const { safeText } = require("./text-safety.cjs");
const escape = (value) =>
  String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
const count = (value) => {
  if (!Number.isSafeInteger(value) || value < 0)
    throw new Error("Invalid metric count");
  return value;
};
const date = (value) => {
  if (typeof value !== "string" || Number.isNaN(Date.parse(value)))
    throw new Error("Invalid recorded time");
  return new Intl.DateTimeFormat("ja-JP", {
    timeZone: "Asia/Tokyo",
    year: "numeric",
    month: "long",
    day: "numeric",
  }).format(new Date(value));
};

function renderMetrics(metricPath, context, linkFor) {
  const labels = [
    "フロントエンドのテストケース数",
    "バックエンドのテストケース数",
    "指摘対応件数",
    "フロントエンドのソースSTEP",
    "バックエンドのソースSTEP",
  ];
  if (metricPath === null)
    return `<div class="metrics"><h3>件数・規模</h3><ul>${labels.map((label) => `<li>${label}：未確認</li>`).join("")}</ul></div>`;
  if (typeof metricPath !== "string" || metricPath.includes("#"))
    throw new Error("Invalid metrics path");
  const href = linkFor(context.root, context.outputDir, metricPath);
  const data = JSON.parse(
    fs.readFileSync(path.resolve(context.root, metricPath), "utf8"),
  );
  if (data.schemaVersion !== "project-quality-metrics/1")
    throw new Error("Unsupported metrics schema");
  const tests = (kind) => {
    const item = data.tests[kind];
    if (item === null) return "未確認";
    if (!item || !safeText(item.scope))
      throw new Error("Invalid test metadata");
    return `${count(item.count)}件 <span class="muted">（${escape(item.scope)} 記録日：${escape(date(item.recordedAt))}）</span>`;
  };
  const issue = data.issues;
  if (
    !issue ||
    !Array.isArray(issue.matches) ||
    count(issue.linkedCount) !== issue.matches.length ||
    count(issue.count) !==
      issue.matches.filter((item) => item.counted === true).length ||
    !safeText(issue.rule)
  )
    throw new Error("Invalid issue counts");
  const step = (kind) => {
    const item = data.steps[kind];
    if (
      !item ||
      !Array.isArray(item.files) ||
      count(item.steps) !==
        item.files.reduce((total, file) => total + count(file.steps), 0)
    )
      throw new Error("Invalid STEP counts");
    return `${item.steps} STEP <span class="muted">（${item.files.length}ファイル）</span>`;
  };
  return `<div class="metrics"><h3>件数・規模</h3><ul><li>${labels[0]}：${tests("frontend")}</li><li>${labels[1]}：${tests("backend")}</li><li>${labels[2]}：${issue.count}件 <span class="muted">（関連${issue.linkedCount}件）</span></li><li>${labels[3]}：${step("frontend")}</li><li>${labels[4]}：${step("backend")}</li></ul><p class="muted">集計日：${escape(date(data.measuredAt))}</p><p><a href="${escape(href)}">集計の根拠・対象ファイル</a></p></div>`;
}

module.exports = { renderMetrics };
