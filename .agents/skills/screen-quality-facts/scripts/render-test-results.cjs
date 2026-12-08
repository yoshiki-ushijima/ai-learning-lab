"use strict";

const fs = require("node:fs");
const path = require("node:path");
const { safeText } = require("./text-safety.cjs");
const escape = (v) =>
  String(v)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");

function count(value) {
  if (value === undefined || value === null) return "未記録";
  if (!Number.isSafeInteger(value) || value < 0)
    throw new Error("Invalid result count");
  return String(value);
}
function seed(value) {
  if (value === undefined || value === null) return "未記録";
  if (!Number.isSafeInteger(value)) throw new Error("Invalid seed");
  return String(value);
}
function object(value) {
  if (!value || typeof value !== "object" || Array.isArray(value))
    throw new Error("Result object required");
}
function text(value) {
  if (typeof value !== "string" || !value.trim() || !safeText(value))
    throw new Error("Invalid result text");
  return escape(value);
}
const STRYKER_STATUSES = [
  "Killed",
  "Survived",
  "NoCoverage",
  "Timeout",
  "CompileError",
  "RuntimeError",
];
function rawStryker(source) {
  if (!source || typeof source !== "object" || Array.isArray(source))
    throw new Error("Invalid Stryker report");
  if (
    !source.files ||
    typeof source.files !== "object" ||
    Array.isArray(source.files)
  )
    throw new Error("Missing Stryker files");
  const counts = Object.fromEntries(STRYKER_STATUSES.map((s) => [s, 0]));
  let total = 0;
  for (const file of Object.values(source.files)) {
    if (!file || typeof file !== "object" || !Array.isArray(file.mutants))
      throw new Error("Invalid Stryker file entry");
    for (const mutant of file.mutants) {
      if (
        !mutant ||
        typeof mutant !== "object" ||
        typeof mutant.status !== "string" ||
        !STRYKER_STATUSES.includes(mutant.status)
      )
        throw new Error("Invalid Stryker mutant status");
      counts[mutant.status] += 1;
      total += 1;
    }
  }
  if (total === 0) throw new Error("Missing or empty mutation results");
  return { total, counts };
}
function rows(values) {
  return `<dl>${values.map(([label, value]) => `<dt>${escape(label)}</dt><dd>${value}</dd>`).join("")}</dl>`;
}
function result(entry, layer, kind, context, linkFor) {
  if (entry !== undefined && entry !== null) object(entry);
  if (!entry || Object.hasOwn(entry, "status")) {
    const state = entry?.status ?? "未収集";
    if (!["未確認", "未収集", "未実施", "対象外"].includes(state))
      throw new Error("Invalid result status");
    if (entry && !entry.reason)
      throw new Error("Result status requires reason");
    return `<div class="item"><h3>${layer}</h3><p>${text(state)}${entry ? `（${text(entry.reason)}）` : "（出典未指定）"}</p></div>`;
  }
  for (const key of Object.keys(entry))
    if (
      !["path", "format", "scope", "note", "plan", "instructions"].includes(key)
    )
      throw new Error("Unknown test result field");
  const href = linkFor(context.root, context.outputDir, entry.path);
  if (entry.path.includes("#"))
    throw new Error("Result source must be a JSON file without anchor");
  const source = JSON.parse(
    fs
      .readFileSync(path.resolve(context.root, entry.path), "utf8")
      .replace(/^\uFEFF/, ""),
  );
  const raw = kind === "mutation" && entry.format === "stryker-raw";
  const recordedAt =
    raw && !source.recordedAt ? "未記録" : source.recordedAt;
  const work = raw && !source.work ? "未記録" : source.work;
  const values = [
    ["対象範囲", text(entry.scope)],
    ["出典の記録日時", text(recordedAt)],
    ["作業", text(work)],
  ];
  if (
    kind === "mutation" &&
    ["stryker-review", "stryker-raw", "pit-review"].includes(entry.format)
  ) {
    const frontend = entry.format !== "pit-review";
    if (frontend !== (layer === "フロントエンド"))
      throw new Error("Mutation tool layer mismatch");
    const data = raw
      ? rawStryker(source)
      : frontend
        ? source.stryker
        : source.pit;
    if (!data || !Number.isSafeInteger(data.total) || data.total <= 0)
      throw new Error("Missing or empty mutation results");
    const counts = frontend ? data.counts : data;
    const fields = frontend
      ? [
          "Killed",
          "Survived",
          "NoCoverage",
          "Timeout",
          "CompileError",
          "RuntimeError",
        ]
      : ["killed", "survived", "noCoverage", "timeouts", "errors"];
    values.push(
      ["ツール", frontend ? "Stryker" : "PIT"],
      ["変異総数", count(data.total)],
    );
    for (const [i, field] of fields.entries())
      values.push([
        [
          "検出",
          "生存",
          "未被覆",
          "タイムアウト",
          frontend ? "コンパイルエラー" : "エラー",
          "実行エラー",
        ][i],
        count(counts[field]),
      ]);
  } else if (kind === "property" && entry.format === "property-verification") {
    if (!Array.isArray(source.viewpoints) || !source.viewpoints.length)
      throw new Error("Missing property results");
    values.push(
      ["ツール", text(source.tool)],
      ["出典の実行結果", text(source.status)],
      ["確認観点", source.viewpoints.map(text).join("、")],
      ["プロパティテスト数", count(source.propertyTests ?? source.properties)],
      ["生成試行数（1実行）", count(source.trialsPerRun)],
      ["seed", seed(source.seed)],
      ["別seed", seed(source.validation?.alternateSeed?.seed)],
      ["別seedの失敗数", count(source.validation?.alternateSeed?.failures)],
    );
  } else throw new Error("Unsupported test result format");
  if (entry.note) values.push(["補足・制約", text(entry.note)]);
  for (const [field, label] of [
    ["plan", "観点・守られるべきルール"],
    ["instructions", "実行・再現手順"],
  ]) {
    if (entry[field])
      values.push([
        label,
        `<a href="${escape(linkFor(context.root, context.outputDir, entry[field]))}">${label}</a>`,
      ]);
  }
  values.push(["出典", `<a href="${escape(href)}">結果の管理正本JSON</a>`]);
  return `<div class="item"><h3>${layer}</h3>${rows(values)}</div>`;
}
function renderTestResults(data, context, linkFor) {
  if (data !== undefined && data !== null) {
    object(data);
    for (const key of Object.keys(data))
      if (!["mutation", "property"].includes(key))
        throw new Error("Unknown testResults key");
  }
  return Object.fromEntries(
    ["mutation", "property"].map((kind) => {
      const group = data?.[kind];
      if (group !== undefined && group !== null) {
        object(group);
        for (const key of Object.keys(group))
          if (!["frontend", "backend"].includes(key))
            throw new Error("Unknown result layer");
      }
      return [
        kind,
        ["frontend", "backend"]
          .map((layer) =>
            result(
              group?.[layer],
              layer === "frontend" ? "フロントエンド" : "バックエンド",
              kind,
              context,
              linkFor,
            ),
          )
          .join("\n"),
      ];
    }),
  );
}
module.exports = { renderTestResults };
