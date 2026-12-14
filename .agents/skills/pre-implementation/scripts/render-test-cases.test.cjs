/**
 * 概要: ケース資料生成の特殊文字、入力保持、再生成と出力保護を確認する。
 * What: 実際のCLIを一時領域で実行し、HTML/CSVの観測結果を検証する。
 */
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { spawnSync } = require("node:child_process");

function fixture(t, input) {
  const directory = fs.mkdtempSync(path.join(os.tmpdir(), "case-render-"));
  t.after(() => {
    assert.equal(path.dirname(directory), path.resolve(os.tmpdir()));
    assert.ok(path.basename(directory).startsWith("case-render-"));
    fs.rmSync(directory, { recursive: true, force: true });
  });
  const data = JSON.parse(
    fs.readFileSync(
      path.join(__dirname, "../assets/test-cases-template.json"),
      "utf8",
    ),
  );
  Object.assign(data.cases[0], {
    id: "AUDIT-001",
    title: "生成確認",
    scope: "資料",
    category: "表示",
    precondition: "監査用データ",
    input,
    steps: "表示する",
    expectedResult: "試験値を保持して可視表示する",
  });
  const source = path.join(directory, "cases.json");
  fs.writeFileSync(source, JSON.stringify(data, null, 2));
  return {
    data,
    source,
    html: path.join(directory, "cases.html"),
    csv: path.join(directory, "cases.csv"),
  };
}

function render(files) {
  return spawnSync(
    process.execPath,
    [
      path.join(__dirname, "render-test-cases.cjs"),
      files.source,
      files.html,
      files.csv,
    ],
    { encoding: "utf8" },
  );
}

test("control inputs are visible in HTML/CSV, preserve the JSON, and regenerate identically", (t) => {
  const points = [0, 8, 11, 12, 31, 127, 133, 159];
  const files = fixture(
    t,
    "A" + points.map((p) => String.fromCharCode(p)).join("B"),
  );
  files.data.cases[0].datasets = [
    {
      value: {
        inner:
          "nested" + String.fromCharCode(133) + "line" + String.fromCharCode(0),
      },
    },
  ];
  fs.writeFileSync(files.source, JSON.stringify(files.data, null, 2));
  const before = fs.readFileSync(files.source);
  const result = render(files);
  assert.equal(result.status, 0, result.stderr);
  const outputs = [files.html, files.csv].map((file) =>
    fs.readFileSync(file, "utf8"),
  );
  for (const output of outputs) {
    assert.ok(output.includes("nested\\u0085line\\u0000"));
    for (const point of points) {
      assert.ok(
        !output.includes(String.fromCharCode(point)),
        `raw control U+${point.toString(16)}`,
      );
      assert.ok(output.includes("\\u" + point.toString(16).padStart(4, "0")));
    }
  }
  assert.deepEqual(fs.readFileSync(files.source), before);
  assert.equal(render(files).status, 0);
  assert.deepEqual(
    [files.html, files.csv].map((file) => fs.readFileSync(file, "utf8")),
    outputs,
  );
});

test("ordinary text and line breaks remain readable and HTML input is escaped", (t) => {
  const files = fixture(t, '日本語\n<script>alert("x")</script>&');
  const result = render(files);
  assert.equal(result.status, 0, result.stderr);
  const html = fs.readFileSync(files.html, "utf8");
  const csv = fs.readFileSync(files.csv, "utf8");
  assert.ok(html.includes("日本語<br>&lt;script&gt;"));
  assert.ok(!html.includes('<script>alert("x")</script>'));
  assert.ok(
    csv.startsWith(
      '"ID／根拠","機能／分類","確認内容・前提","具体的入力・操作"\n',
    ),
  );
  assert.ok(csv.includes('日本語\n<script>alert(""x"")</script>&'));
});

test("an input file cannot be overwritten by the output", (t) => {
  const files = fixture(t, "普通の値");
  const before = fs.readFileSync(files.source);
  files.html = files.source;
  const result = render(files);
  assert.notEqual(result.status, 0);
  assert.deepEqual(fs.readFileSync(files.source), before);
});

test("an existing hard-link output cannot overwrite the input", (t) => {
  const files = fixture(t, "普通の値");
  const before = fs.readFileSync(files.source);
  fs.linkSync(files.source, files.html);
  assert.notEqual(render(files).status, 0);
  assert.deepEqual(fs.readFileSync(files.source), before);
});

test("HTML and CSV aliases cannot overwrite each other", (t) => {
  const files = fixture(t, "普通の値");
  fs.writeFileSync(files.html, "既存の成果物");
  fs.linkSync(files.html, files.csv);
  assert.notEqual(render(files).status, 0);
  assert.equal(fs.readFileSync(files.html, "utf8"), "既存の成果物");
});

test(
  "Windows case aliases cannot overwrite the input",
  { skip: process.platform !== "win32" },
  (t) => {
    const files = fixture(t, "普通の値");
    const before = fs.readFileSync(files.source);
    files.html = path.join(path.dirname(files.source), "CASES.JSON");
    assert.notEqual(render(files).status, 0);
    assert.deepEqual(fs.readFileSync(files.source), before);
  },
);

for (const [name, count, mixed] of [
  ["single", 1, false],
  ["uniform", 2, false],
  ["mixed", 2, true],
]) {
  test(`${name} case statuses and pending recheck conditions appear in both outputs`, (t) => {
    const files = fixture(t, "普通の値");
    const first = files.data.cases[0];
    Object.assign(first, {
      agreement: "確認待ち",
      selectionStatus: "保留",
      recheckCondition: "再確認条件-ONE",
    });
    if (count === 2)
      files.data.cases.push({
        ...first,
        id: "AUDIT-002",
        ...(mixed
          ? {
              agreement: "合意済み",
              selectionStatus: "対象外",
              recheckCondition: "再確認条件-TWO",
            }
          : {}),
      });
    fs.writeFileSync(files.source, JSON.stringify(files.data, null, 2));
    const before = fs.readFileSync(files.source);
    assert.equal(render(files).status, 0);
    for (const file of [files.html, files.csv]) {
      const output = fs.readFileSync(file, "utf8");
      for (const entry of files.data.cases) {
        assert.ok(output.includes(entry.agreement));
        assert.ok(output.includes(entry.selectionStatus));
        assert.ok(output.includes(entry.recheckCondition));
      }
    }
    assert.deepEqual(fs.readFileSync(files.source), before);
  });
}

test("a status outside the vocabulary stops generation before writing", (t) => {
  const files = fixture(t, "普通の値");
  files.data.cases[0].agreement = "OK";
  fs.writeFileSync(files.source, JSON.stringify(files.data, null, 2));
  const result = render(files);
  assert.notEqual(result.status, 0);
  assert.match(String(result.stderr), /agreement="OK"/u);
  assert.equal(fs.existsSync(files.html), false);
});

test("prototype property names remain identifiable as dataset keys", (t) => {
  const files = fixture(t, "普通の値");
  files.data.cases[0].datasets = [
    JSON.parse(
      '{"constructor":"原文","__proto__":"試験値","toString":"期待値"}',
    ),
  ];
  fs.writeFileSync(files.source, JSON.stringify(files.data, null, 2));
  assert.equal(render(files).status, 0);
  for (const file of [files.html, files.csv]) {
    const output = fs.readFileSync(file, "utf8");
    for (const key of ["constructor", "__proto__", "toString"])
      assert.ok(output.includes(`条件（${key}）`));
    assert.ok(!output.includes("[native code]"));
    assert.ok(
      output.includes("原文") &&
        output.includes("試験値") &&
        output.includes("期待値"),
    );
  }
});

test("missing outputs under directory aliases cannot overwrite each other", (t) => {
  const files = fixture(t, "普通の値");
  const actual = path.join(path.dirname(files.source), "actual");
  const alias = path.join(path.dirname(files.source), "alias");
  fs.mkdirSync(actual);
  fs.symlinkSync(actual, alias, "junction");
  files.html = path.join(actual, "new", "result");
  files.csv = path.join(alias, "new", "result");
  const before = fs.readFileSync(files.source);
  assert.notEqual(render(files).status, 0);
  assert.ok(!fs.existsSync(files.html));
  assert.deepEqual(fs.readFileSync(files.source), before);
});

test("an empty custom label retains the input key fallback", (t) => {
  const files = fixture(t, "普通の値");
  files.data.presentation.datasetLabels.customKey = "";
  files.data.cases[0].datasets = [{ customKey: "値" }];
  fs.writeFileSync(files.source, JSON.stringify(files.data, null, 2));
  assert.equal(render(files).status, 0);
  for (const file of [files.html, files.csv]) {
    assert.ok(fs.readFileSync(file, "utf8").includes("条件（customKey）：値"));
  }
});
