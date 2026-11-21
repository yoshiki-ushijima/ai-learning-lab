import {
  mkdirSync,
  readFileSync,
  writeFileSync,
} from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const repositoryRoot = resolve(
  dirname(fileURLToPath(import.meta.url)),
  "..",
);
const frontendSummaryPath = resolve(
  repositoryRoot,
  "coverage/frontend/coverage-summary.json",
);
const backendXmlPath = resolve(
  repositoryRoot,
  "coverage/backend/jacoco.xml",
);
const outputPath = resolve(repositoryRoot, "coverage/index.html");

function readRequired(path) {
  try {
    return readFileSync(path, "utf8");
  } catch (error) {
    throw new Error(`Coverage report is missing: ${path}`, { cause: error });
  }
}

function percentage(covered, missed) {
  const total = covered + missed;
  return total === 0 ? 100 : (covered / total) * 100;
}

function formatPercentage(value) {
  return `${Number(value).toFixed(2)}%`;
}

function backendCounter(xml, type) {
  const matches = [...xml.matchAll(
    new RegExp(
      `<counter type="${type}" missed="(\\d+)" covered="(\\d+)"/>`,
      "g",
    ),
  )];
  const counter = matches.at(-1);
  if (!counter) {
    throw new Error(`JaCoCo counter is missing: ${type}`);
  }
  return {
    missed: Number(counter[1]),
    covered: Number(counter[2]),
  };
}

function metricMarkup(label, covered, total, pct) {
  const width = Math.max(0, Math.min(100, pct));
  return `
    <div class="metric">
      <div class="metric-heading">
        <span>${label}</span>
        <strong>${formatPercentage(pct)}</strong>
      </div>
      <div class="meter" aria-label="${label} ${formatPercentage(pct)}">
        <span style="width:${width}%"></span>
      </div>
      <p>${covered.toLocaleString("ja-JP")} / ${total.toLocaleString("ja-JP")}</p>
    </div>
  `;
}

function gateMarkup(label, pct, minimum) {
  const passed = pct >= minimum;
  return `
    <p class="gate ${passed ? "pass" : "fail"}">
      <strong>判定 ${passed ? "PASS" : "FAIL"}</strong>
      <span>${label}の行カバレッジ目標 ${minimum.toFixed(2)}%</span>
    </p>
  `;
}

const frontend = JSON.parse(readRequired(frontendSummaryPath));
const frontendTotal = frontend.total;
if (!frontendTotal) {
  throw new Error("Vitest coverage summary does not contain total metrics.");
}

const backendXml = readRequired(backendXmlPath);
const instruction = backendCounter(backendXml, "INSTRUCTION");
const line = backendCounter(backendXml, "LINE");
const branch = backendCounter(backendXml, "BRANCH");
const method = backendCounter(backendXml, "METHOD");

const backend = {
  instructions: {
    covered: instruction.covered,
    total: instruction.covered + instruction.missed,
    pct: percentage(instruction.covered, instruction.missed),
  },
  lines: {
    covered: line.covered,
    total: line.covered + line.missed,
    pct: percentage(line.covered, line.missed),
  },
  branches: {
    covered: branch.covered,
    total: branch.covered + branch.missed,
    pct: percentage(branch.covered, branch.missed),
  },
  methods: {
    covered: method.covered,
    total: method.covered + method.missed,
    pct: percentage(method.covered, method.missed),
  },
};

const generatedAt = new Intl.DateTimeFormat("ja-JP", {
  timeZone: "Asia/Tokyo",
  dateStyle: "medium",
  timeStyle: "medium",
}).format(new Date());

const frontendLineThreshold = 50;
const backendLineThreshold = 90;

const html = `<!doctype html>
<html lang="ja">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light">
<title>カバレッジレポート</title>
<style>
:root{color-scheme:light;--ink:#1f2933;--muted:#5d6b7a;--line:#d7dde5;--accent:#1f6feb;--accent-dark:#174ea6;--page:#eef2f6;--panel:#fff}
*{box-sizing:border-box}body{margin:0;background:var(--page);color:var(--ink);font-family:"Yu Gothic UI","Meiryo",sans-serif;line-height:1.6}.document{max-width:1180px;margin:24px auto;border:1px solid var(--line);border-radius:14px;background:var(--panel);box-shadow:0 10px 30px rgb(31 41 51 / 8%);overflow:hidden}.hero{padding:32px 40px;background:linear-gradient(120deg,#174ea6,#1f6feb);color:white}.eyebrow{margin:0 0 5px;font-size:13px;font-weight:700;letter-spacing:.08em;opacity:.88}h1{margin:0;font-size:clamp(27px,4vw,38px);line-height:1.3}.subtitle{max-width:760px;margin:8px 0 0;color:rgb(255 255 255 / 88%)}.generated{margin:18px 0 0;font-size:13px;opacity:.9}.main{padding:30px 40px 40px}.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px}.card{border:1px solid var(--line);border-radius:11px;background:#fbfcfe;padding:22px}.card-header{display:flex;align-items:center;justify-content:space-between;gap:15px;padding-bottom:14px;border-bottom:1px solid var(--line)}h2{margin:0;font-size:21px}.tool{padding:3px 9px;border-radius:999px;background:#eaf2ff;color:var(--accent-dark);font-size:12px;font-weight:700}.gate{display:flex;justify-content:space-between;gap:12px;margin:14px 0 0;padding:8px 10px;border-radius:6px;font-size:12px}.gate.pass{background:#e5f5ec;color:#17643a}.gate.fail{background:#fff0ee;color:#a62b22}.metric-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px;margin:18px 0}.metric{padding:12px;border:1px solid var(--line);border-radius:8px;background:white}.metric-heading{display:flex;justify-content:space-between;gap:12px;font-size:13px}.metric-heading strong{color:var(--accent-dark)}.meter{height:9px;margin:8px 0 5px;overflow:hidden;border-radius:999px;background:#dfe7ef}.meter span{display:block;height:100%;border-radius:inherit;background:#2a9d62}.metric p{margin:0;color:var(--muted);font-size:12px}.open-report{display:inline-flex;min-height:40px;align-items:center;justify-content:center;padding:8px 14px;border-radius:6px;background:var(--accent);color:white;font-weight:700;text-decoration:none}.open-report:hover{background:var(--accent-dark)}.note{margin:22px 0 0;padding:12px 14px;border:1px solid #efd36e;border-radius:8px;background:#fff8df;color:#604000;font-size:13px}.links{display:flex;flex-wrap:wrap;gap:12px;margin-top:24px}a{color:var(--accent-dark);text-underline-offset:3px}@media(max-width:760px){.hero,.main{padding:24px 18px}.document{margin:0;border:0;border-radius:0}.grid,.metric-grid{grid-template-columns:1fr}.gate{align-items:flex-start;flex-direction:column}}@media print{body{background:white}.document{margin:0;max-width:none;border:0;box-shadow:none}.hero{color:black;background:white;border-bottom:3px solid var(--accent)}.subtitle,.generated{color:var(--muted);opacity:1}}
</style>
</head>
<body>
<article class="document">
  <header class="hero">
    <p class="eyebrow">COVERAGE REPORT</p>
    <h1>テストカバレッジ</h1>
    <p class="subtitle">フロントエンドとバックエンドのテストカバレッジを、HTMLの詳細レポートへリンクする。</p>
    <p class="generated">生成日時: ${generatedAt}</p>
  </header>
  <main class="main">
    <div class="grid">
      <section class="card" aria-labelledby="frontend-title">
        <div class="card-header">
          <h2 id="frontend-title">フロントエンド</h2>
          <span class="tool">Vitest v8</span>
        </div>
        ${gateMarkup("Vitest", frontendTotal.lines.pct, frontendLineThreshold)}
        <div class="metric-grid">
          ${metricMarkup("行", frontendTotal.lines.covered, frontendTotal.lines.total, frontendTotal.lines.pct)}
          ${metricMarkup("ステートメント", frontendTotal.statements.covered, frontendTotal.statements.total, frontendTotal.statements.pct)}
          ${metricMarkup("分岐", frontendTotal.branches.covered, frontendTotal.branches.total, frontendTotal.branches.pct)}
          ${metricMarkup("関数", frontendTotal.functions.covered, frontendTotal.functions.total, frontendTotal.functions.pct)}
        </div>
        <a class="open-report" href="frontend/index.html">フロント詳細レポートを開く</a>
      </section>
      <section class="card" aria-labelledby="backend-title">
        <div class="card-header">
          <h2 id="backend-title">バックエンド</h2>
          <span class="tool">JaCoCo</span>
        </div>
        ${gateMarkup("JaCoCo", backend.lines.pct, backendLineThreshold)}
        <div class="metric-grid">
          ${metricMarkup("行", backend.lines.covered, backend.lines.total, backend.lines.pct)}
          ${metricMarkup("命令", backend.instructions.covered, backend.instructions.total, backend.instructions.pct)}
          ${metricMarkup("分岐", backend.branches.covered, backend.branches.total, backend.branches.pct)}
          ${metricMarkup("メソッド", backend.methods.covered, backend.methods.total, backend.methods.pct)}
        </div>
        <a class="open-report" href="backend/index.html">バックエンド詳細レポートを開く</a>
      </section>
    </div>
    <p class="note">カバレッジは「テストで通過した実行量」を示す指標であり、機能の正しさや要件充足を単独では保証しない。しきい値違反ではなく、詳細レポートの未通過箇所をレビューしてテストを補強する。</p>
    <div class="links">
      <a href="../docs/テスト仕様書/テスト仕様書.md">テスト仕様書</a>
      <a href="../docs/テスト結果/テスト結果.html">テスト結果報告書</a>
      <a href="../test-evidence/index.html">画面テストエビデンス</a>
    </div>
  </main>
</article>
</body>
</html>
`;

mkdirSync(dirname(outputPath), { recursive: true });
writeFileSync(outputPath, html, "utf8");
console.log(`Coverage dashboard generated: ${outputPath}`);
