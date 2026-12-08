#!/usr/bin/env node
"use strict";

// 既存の手編集済み画面は、指定ハッシュが一致した場合だけ対象欄を更新する。
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const { renderMetrics } = require("./render-project-metrics.cjs");
const { linkFor } = require("./render-screen-quality-report.cjs");
const start = "<!-- quality-metrics:start -->";
const end = "<!-- quality-metrics:end -->";
const heading = '<h2 id="records">実行・レビューの記録</h2>';

function main() {
  const [metrics, index, expected, ...extra] = process.argv.slice(2);
  if (
    !metrics ||
    !index ||
    !/^[a-f\d]{64}$/i.test(expected || "") ||
    extra.length
  )
    throw new Error(
      "Usage: node update-existing-report-metrics.cjs <metrics.json> <index.html> <expected-sha256>",
    );
  const root = fs.realpathSync(process.cwd());
  const actual = fs.realpathSync(path.resolve(root, index));
  const relative = path.relative(root, actual);
  if (
    !relative ||
    relative === ".." ||
    relative.startsWith(`..${path.sep}`) ||
    path.isAbsolute(relative) ||
    fs.lstatSync(path.resolve(root, index)).isSymbolicLink()
  )
    throw new Error("Index must be a regular file inside the project");
  const original = fs.readFileSync(actual);
  const hash = crypto.createHash("sha256").update(original).digest("hex");
  if (hash.toLowerCase() !== expected.toLowerCase())
    throw new Error("Index changed; refusing to overwrite");
  const html = original.toString("utf8");
  const content = `${start}${renderMetrics(metrics, { root, outputDir: path.dirname(actual) }, linkFor)}${end}`;
  const starts = html.split(start).length - 1;
  const ends = html.split(end).length - 1;
  let updated;
  if (starts === 0 && ends === 0) {
    if (html.split(heading).length !== 2)
      throw new Error("Expected exactly one records heading");
    updated = html.replace(heading, `${heading}\n    ${content}`);
  } else if (
    starts === 1 &&
    ends === 1 &&
    html.indexOf(start) < html.indexOf(end)
  ) {
    updated =
      html.slice(0, html.indexOf(start)) +
      content +
      html.slice(html.indexOf(end) + end.length);
  } else throw new Error("Invalid metric markers");
  if (updated === html) {
    console.log("Unchanged: reused existing output");
    return;
  }
  if (
    crypto
      .createHash("sha256")
      .update(fs.readFileSync(actual))
      .digest("hex") !== hash
  )
    throw new Error("Index changed during update");
  const temporary = `${actual}.metrics-${process.pid}.tmp`;
  try {
    fs.writeFileSync(temporary, updated, { encoding: "utf8", flag: "wx" });
    fs.renameSync(temporary, actual);
  } finally {
    if (fs.existsSync(temporary)) fs.unlinkSync(temporary);
  }
  console.log(`Updated: ${relative}`);
}
try {
  main();
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
