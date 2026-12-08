"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const os = require("node:os");
const { spawnSync } = require("node:child_process");
const renderer = path.resolve(__dirname, "render-screen-quality-report.cjs");
const template = path.resolve(
  __dirname,
  "../assets/screen-quality-report-data.template.json",
);

function setup(t) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), "screen-quality-report-"));
  t.after(() => fs.rmSync(root, { recursive: true, force: true }));
  fs.mkdirSync(path.join(root, "report"));
  fs.mkdirSync(path.join(root, "source"));
  const data = JSON.parse(fs.readFileSync(template, "utf8"));
  data.screenName = "検索画面";
  data.collectedDate = "2026-10-28";
  return { root, data };
}
function run(root, data) {
  fs.writeFileSync(path.join(root, "data.json"), JSON.stringify(data));
  return spawnSync(
    process.execPath,
    [renderer, "data.json", "report/index.html"],
    { cwd: root, encoding: "utf8" },
  );
}

test("資料が未収集でも固定された全項目と状態を表示する", (t) => {
  const { root, data } = setup(t);
  const result = run(root, data);
  assert.equal(result.status, 0, result.stderr);
  const html = fs.readFileSync(path.join(root, "report/index.html"), "utf8");
  const headings = [...html.matchAll(/<h2 id="([^"]+)">/g)].map((x) => x[1]);
  assert.deepEqual(headings, [
    "facts",
    "coverage",
    "sources",
    "mutation-results",
    "property-results",
    "records",
    "screens",
    "open-items",
  ]);
  for (const label of [
    "フロントエンドの詳細表示",
    "画面実装の詳細表示",
    "フロントエンド集計データ",
    "バックエンドの詳細表示",
    "基本設計",
    "詳細設計",
    "画面プレビュー・操作設計",
    "受け入れ条件",
    "確認ケース",
    "確認ケースの管理正本",
    "ケース別の確認記録",
    "変異テストの記録",
    "レビュー対応の記録",
    "指摘一覧",
  ])
    assert.ok(html.includes(label));
  assert.ok(html.includes("画面画像：未確認"));
  for (const label of [
    "フロントエンドのテストケース数",
    "バックエンドのテストケース数",
    "指摘対応件数",
    "フロントエンドのソースSTEP",
    "バックエンドのソースSTEP",
  ])
    assert.ok(html.includes(`${label}：未確認`));
  assert.ok(!html.includes("{{"));
});

test("実在する出典・画像と対象外理由を表示し、記入値を安全にエスケープする", (t) => {
  const { root, data } = setup(t);
  fs.writeFileSync(path.join(root, "source", "設計.html"), "source");
  fs.writeFileSync(path.join(root, "source", "image.png"), "image");
  data.screenName = "検索 <画面>";
  data.identifiers = ["S-002"];
  data.design.basic = { path: "source/設計.html#section", note: "参照 <仕様>" };
  data.coverage.backend = { status: "対象外", reason: "対象なし" };
  data.images = [
    {
      path: "source/image.png",
      label: "初期 <表示>",
      recordedDate: "2026-10-25",
    },
  ];
  data.openItems = ["証跡を確認 <必要>"];
  const result = run(root, data);
  assert.equal(result.status, 0, result.stderr);
  const html = fs.readFileSync(path.join(root, "report/index.html"), "utf8");
  assert.match(html, /検索 &lt;画面&gt;/);
  assert.match(html, /\.\.\/source\/%E8%A8%AD%E8%A8%88\.html#section/);
  assert.match(html, /対象外（対象なし）/);
  assert.match(html, /初期 &lt;表示&gt;/);
  assert.ok(!html.includes("<画面>"));
});

test("同じ出力を再利用し、入力変更や範囲外・不在の参照では上書きしない", (t) => {
  const { root, data } = setup(t);
  assert.equal(run(root, data).status, 0);
  const target = path.join(root, "report/index.html");
  const original = fs.readFileSync(target, "utf8");
  assert.match(run(root, data).stdout, /再利用/);
  data.screenName = "別の画面";
  assert.notEqual(run(root, data).status, 0);
  assert.equal(fs.readFileSync(target, "utf8"), original);
  data.screenName = "検索画面";
  data.design.basic = "../outside.html";
  assert.notEqual(run(root, data).status, 0);
  data.design.basic = "source/missing.html";
  assert.notEqual(run(root, data).status, 0);
  data.design.basic = { status: "対象外" };
  assert.notEqual(run(root, data).status, 0);
  assert.equal(fs.readFileSync(target, "utf8"), original);
});

test("変異の内訳を出典から抽出し、欠測を0件にせず秘密の本文を転記しない", (t) => {
  const { root, data } = setup(t);
  fs.writeFileSync(
    path.join(root, "source/mutation.json"),
    JSON.stringify({
      work: "WORK-test",
      recordedAt: "2026-10-25T00:00:00Z",
      stryker: {
        total: 10,
        counts: { Killed: 6, Survived: 2, NoCoverage: 1, Timeout: 1 },
        remaining: [{ source: "NEVER_COPY_RAW_SOURCE" }],
      },
      pit: {
        total: 2,
        killed: 1,
        survived: 1,
        noCoverage: 0,
        errors: 0,
        timeouts: 0,
      },
    }),
  );
  const entry = {
    path: "source/mutation.json",
    scope: "認証",
    format: "stryker-review",
  };
  data.testResults.mutation = {
    frontend: entry,
    backend: { ...entry, format: "pit-review" },
  };
  const result = run(root, data);
  assert.equal(result.status, 0, result.stderr);
  const html = fs.readFileSync(path.join(root, "report/index.html"), "utf8");
  assert.match(html, /検出<\/dt><dd>6<\/dd>/);
  assert.match(html, /タイムアウト<\/dt><dd>1<\/dd>/);
  assert.match(html, /実行エラー<\/dt><dd>未記録<\/dd>/);
  assert.ok(!html.includes("NEVER_COPY_RAW_SOURCE"));
});

test("生のStrykerレポートは日時・作業IDを未記録として内訳を抽出する", (t) => {
  const { root, data } = setup(t);
  fs.writeFileSync(
    path.join(root, "source/raw-mutation.json"),
    JSON.stringify({
      schemaVersion: "1.0",
      files: {
        "src/a.ts": {
          mutants: [
            { status: "Killed", source: "NEVER_COPY_RAW_SOURCE" },
            { status: "Survived" },
            { status: "Killed" },
          ],
        },
        "src/b.ts": { mutants: [{ status: "NoCoverage" }] },
      },
    }),
  );
  data.testResults.mutation.frontend = {
    path: "source/raw-mutation.json",
    format: "stryker-raw",
    scope: "認証",
  };
  const result = run(root, data);
  assert.equal(result.status, 0, result.stderr);
  const html = fs.readFileSync(path.join(root, "report/index.html"), "utf8");
  assert.match(html, /出典の記録日時<\/dt><dd>未記録<\/dd>/);
  assert.match(html, /作業<\/dt><dd>未記録<\/dd>/);
  assert.match(html, /変異総数<\/dt><dd>4<\/dd>/);
  assert.match(html, /検出<\/dt><dd>2<\/dd>/);
  assert.match(html, /実行エラー<\/dt><dd>0<\/dd>/);
  assert.ok(!html.includes("NEVER_COPY_RAW_SOURCE"));
});

test("生成テストの失敗・負のseed・件数をそのまま表示し、反例本文を転記しない", (t) => {
  const { root, data } = setup(t);
  fs.writeFileSync(
    path.join(root, "source/property.json"),
    JSON.stringify({
      work: "WORK-test",
      recordedAt: "2026-10-31T00:00:00Z",
      tool: "fast-check",
      status: "失敗",
      properties: 3,
      trialsPerRun: 500,
      seed: -123,
      viewpoints: ["PBT-001"],
      minimizedInput: "NEVER_COPY_COUNTEREXAMPLE",
      validation: { alternateSeed: { seed: 456, failures: 1 } },
    }),
  );
  data.testResults.property.frontend = {
    path: "source/property.json",
    format: "property-verification",
    scope: "DOM <操作>",
  };
  const result = run(root, data);
  assert.equal(result.status, 0, result.stderr);
  const html = fs.readFileSync(path.join(root, "report/index.html"), "utf8");
  for (const value of [
    "<dd>失敗</dd>",
    "<dd>-123</dd>",
    "<dd>500</dd>",
    "DOM &lt;操作&gt;",
  ])
    assert.ok(html.includes(value));
  assert.match(html, /別seedの失敗数<\/dt><dd>1<\/dd>/);
  assert.ok(!html.includes("NEVER_COPY_COUNTEREXAMPLE"));
});

test("旧フォーマットも未収集として表示し、未実施の理由を保持する", (t) => {
  const { root, data } = setup(t);
  delete data.testResults;
  assert.equal(run(root, data).status, 0);
  const html = fs.readFileSync(path.join(root, "report/index.html"), "utf8");
  assert.match(html, /未収集（出典未指定）/);
  fs.unlinkSync(path.join(root, "report/index.html"));
  data.testResults = {
    property: { frontend: { status: "未実施", reason: "実行環境なし" } },
  };
  assert.equal(run(root, data).status, 0);
  assert.match(
    fs.readFileSync(path.join(root, "report/index.html"), "utf8"),
    /未実施（実行環境なし）/,
  );
});

test("不正な結果・対象外理由の欠落・空の変異・出典の範囲外を拒否する", (t) => {
  const { root, data } = setup(t);
  fs.writeFileSync(
    path.join(root, "source/empty.json"),
    JSON.stringify({
      work: "WORK-test",
      recordedAt: "2026-10-31",
      stryker: { total: 0 },
    }),
  );
  for (const results of [
    [],
    { mutation: 123 },
    { property: { frontend: { status: "対象外" } } },
    {
      mutation: {
        frontend: {
          path: "source/empty.json",
          scope: "認証",
          format: "stryker-review",
        },
      },
    },
    {
      mutation: {
        frontend: {
          path: "source/empty.json",
          scope: "認証",
          format: "stryker-raw",
        },
      },
    },
    {
      property: {
        frontend: {
          path: "../outside.json",
          scope: "認証",
          format: "property-verification",
        },
      },
    },
  ]) {
    data.testResults = results;
    assert.notEqual(run(root, data).status, 0);
    assert.ok(!fs.existsSync(path.join(root, "report/index.html")));
  }
});
