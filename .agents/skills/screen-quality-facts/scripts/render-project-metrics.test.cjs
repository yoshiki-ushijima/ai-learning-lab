"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const os = require("node:os");
const { spawnSync } = require("node:child_process");
const { renderMetrics } = require("./render-project-metrics.cjs");
const { linkFor } = require("./render-screen-quality-report.cjs");
const updater = path.resolve(__dirname, "update-existing-report-metrics.cjs");
const crypto = require("node:crypto");

function setup(t) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), "quality-metrics-"));
  t.after(() => fs.rmSync(root, { recursive: true, force: true }));
  fs.mkdirSync(path.join(root, "report"));
  const data = {
    schemaVersion: "project-quality-metrics/1",
    measuredAt: "2026-10-27T22:00:00Z",
    tests: {
      frontend: {
        count: 7,
        scope: "機能別の記録",
        recordedAt: "2026-10-26T13:00:00Z",
      },
      backend: null,
    },
    issues: {
      count: 1,
      linkedCount: 2,
      rule: "ケースIDと状態欄の条件",
      matches: [{ counted: true }, { counted: false }],
    },
    steps: {
      frontend: { steps: 12, files: [{ steps: 12 }] },
      backend: { steps: 9, files: [{ steps: 4 }, { steps: 5 }] },
    },
  };
  fs.writeFileSync(
    path.join(root, "report", "metrics.json"),
    JSON.stringify(data),
  );
  return {
    root,
    data,
    context: { root, outputDir: path.join(root, "report") },
  };
}

test("記録済み件数・対象と未確認を区別しSTEPと根拠を表示する", (t) => {
  const { data, context } = setup(t);
  const html = renderMetrics("report/metrics.json", context, linkFor);
  assert.match(html, /フロントエンドのテストケース数：7件/);
  assert.match(html, /バックエンドのテストケース数：未確認/);
  assert.match(html, /指摘対応件数：1件/);
  assert.match(html, /フロントエンドのソースSTEP：12 STEP/);
  assert.match(html, /バックエンドのソースSTEP：9 STEP/);
  assert.match(html, /集計日：2026年10月28日/);
  assert.ok(!html.includes("ケースIDと状態欄の条件"));
  data.issues.count = 2;
  fs.writeFileSync(
    path.join(context.root, "report", "metrics.json"),
    JSON.stringify(data),
  );
  assert.throws(
    () => renderMetrics("report/metrics.json", context, linkFor),
    /Invalid issue counts/,
  );
});

test("既存画面の記録欄だけを更新し、異なるハッシュでは上書きしない", (t) => {
  const { root } = setup(t);
  const target = path.join(root, "report", "index.html");
  const original =
    '<h1>保存</h1><h2 id="records">実行・レビューの記録</h2><p>既存記録</p>';
  fs.writeFileSync(target, original);
  const hash = (value) =>
    crypto.createHash("sha256").update(value).digest("hex");
  const run = (expected) =>
    spawnSync(
      process.execPath,
      [updater, "report/metrics.json", "report/index.html", expected],
      { cwd: root, encoding: "utf8" },
    );
  assert.notEqual(run("0".repeat(64)).status, 0);
  assert.equal(fs.readFileSync(target, "utf8"), original);
  assert.equal(run(hash(original)).status, 0);
  const updated = fs.readFileSync(target, "utf8");
  assert.ok(updated.includes("既存記録"));
  assert.ok(updated.includes("フロントエンドのテストケース数：7件"));
  assert.match(run(hash(updated)).stdout, /reused/);
  assert.equal(fs.readFileSync(target, "utf8"), updated);
});
