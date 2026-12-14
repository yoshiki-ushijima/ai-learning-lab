/**
 * 概要: Skillのスクリプトを検査する。CIとローカルで同じ入口を使う。
 * How: 各テストファイルを個別に実行し、1つでも失敗したら終了コード1を返す。
 * What: 対象はSTEPSに列挙したテストファイル。列挙が無い場合は失敗させる。
 */
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const repoRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const STEPS = [
  '.agents/skills/pre-implementation/scripts/case-status-vocabulary.test.cjs',
  '.agents/skills/pre-implementation/scripts/render-test-cases.test.cjs',
  '.agents/skills/screen-quality-facts/scripts/report-shape.test.cjs',
  '.agents/skills/screen-quality-facts/scripts/report-status-vocabulary.test.cjs',
  '.agents/skills/screen-quality-facts/scripts/collect-quality-facts.test.cjs',
  '.agents/skills/screen-quality-facts/scripts/render-quality-facts.test.cjs',
  '.agents/skills/screen-quality-facts/scripts/render-project-metrics.test.cjs',
  '.agents/skills/screen-quality-facts/scripts/render-screen-quality-report.test.cjs',
];

if (!STEPS.length) {
  console.error('テストファイルが列挙されていません。');
  process.exit(1);
}

for (const file of STEPS) {
  console.log(`== ${file}`);
  const result = spawnSync(process.execPath, ['--test', file], {
    cwd: repoRoot,
    stdio: 'inherit',
  });
  if (result.status !== 0) {
    console.error(`テストが失敗しました: ${file}`);
    process.exit(result.status ?? 1);
  }
}
