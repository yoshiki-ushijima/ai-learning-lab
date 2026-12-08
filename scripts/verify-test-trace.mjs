/**
 * 概要: テスト計画と確認ケースの対応を決定論的に検査する。
 * How: 管理用JSONを読み、ID・参照・観点・計画件数・設計根拠・実テストリンクを照合する。
 */
import { existsSync, readFileSync } from 'node:fs';
import { dirname, extname, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const repositoryRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const planPath = resolve(repositoryRoot, 'docs/設計書/テスト設計/ログイン/test-plan.json');
const casesPath = resolve(repositoryRoot, 'docs/設計書/テスト設計/ログイン/cases.json');
const acceptancePath = resolve(repositoryRoot, 'docs/設計書/詳細設計/受け入れ条件.md');
const errors = [];
const warnings = [];

function addError(code, message) {
  errors.push({ code, message });
}

function addWarning(code, message) {
  warnings.push({ code, message });
}

function isObject(value) {
  return value !== null && typeof value === 'object' && !Array.isArray(value);
}

function isText(value) {
  return typeof value === 'string' && value.trim().length > 0;
}

function isPlanId(value) {
  return (
    isText(value) &&
    value.startsWith('TP-LOGIN-') &&
    value.length === 12 &&
    /^[0-9]{3}$/.test(value.slice(9))
  );
}

function isCaseId(value) {
  return (
    isText(value) &&
    value.startsWith('LOGIN-TC-') &&
    value.length === 12 &&
    /^[0-9]{3}$/.test(value.slice(9))
  );
}

function readJson(path, label) {
  if (!existsSync(path)) throw new Error(label + ' が見つかりません: ' + path);
  try {
    return JSON.parse(readFileSync(path, 'utf8'));
  } catch (error) {
    throw new Error(label + ' のJSONが不正です: ' + error.message, { cause: error });
  }
}

function isInsideRepository(path) {
  return path === repositoryRoot || path.startsWith(repositoryRoot + sep);
}

function requireTextArray(value, code, label) {
  if (!Array.isArray(value)) {
    addError(code, label + ' は配列が必要です。');
    return [];
  }
  if (value.length === 0) {
    addError(code, label + ' は1件以上必要です。');
    return [];
  }
  const result = [];
  for (const item of value) {
    if (!isText(item)) {
      addError(code, label + ' に空でない文字列以外の値があります。');
    } else {
      result.push(item);
    }
  }
  return result;
}

function checkDesignSource(source, caseId) {
  if (!isText(source)) {
    addError('TRACE-018', caseId + ' の designSources に空の値があります。');
    return;
  }
  const separator = source.indexOf('#');
  const filePart = separator === -1 ? source : source.slice(0, separator);
  const anchor = separator === -1 ? '' : source.slice(separator + 1);
  const path = resolve(repositoryRoot, filePart);
  if (!isInsideRepository(path)) {
    addError('TRACE-018', caseId + ' の設計根拠がリポジトリ外を指しています: ' + source);
    return;
  }
  if (!existsSync(path)) {
    addError('TRACE-018', caseId + ' の設計根拠ファイルがありません: ' + filePart);
    return;
  }
  if (!anchor || !filePart.toLowerCase().endsWith('.html')) return;
  const html = readFileSync(path, 'utf8');
  const quoted = [
    'id="' + anchor + '"',
    'id=\x27' + anchor + '\x27',
    'name="' + anchor + '"',
    'name=\x27' + anchor + '\x27',
  ];
  if (!quoted.some((candidate) => html.includes(candidate))) {
    addError('TRACE-018', caseId + ' の設計根拠アンカーがありません: ' + source);
  }
}

function resolveTestFile(filePart) {
  const base = resolve(repositoryRoot, filePart);
  if (existsSync(base)) return base;
  if (extname(base)) return base;
  for (const extension of ['.java', '.ts', '.tsx', '.js', '.jsx', '.mjs', '.cjs']) {
    const candidate = base + extension;
    if (existsSync(candidate)) return candidate;
  }
  return base;
}

function checkTestReference(reference, caseId) {
  const trimmed = reference.trim();
  const separator = trimmed.indexOf('#');
  if (separator <= 0 || separator === trimmed.length - 1) {
    addError('TRACE-021', caseId + ' の実テスト参照形式が不正です: ' + trimmed);
    return;
  }
  const filePart = trimmed.slice(0, separator);
  const testName = trimmed.slice(separator + 1);
  const path = resolveTestFile(filePart);
  if (!isInsideRepository(path)) {
    addError('TRACE-021', caseId + ' の実テストがリポジトリ外を指しています: ' + trimmed);
    return;
  }
  if (!existsSync(path)) {
    addError('TRACE-021', caseId + ' の実テストファイルがありません: ' + filePart);
    return;
  }
  const source = readFileSync(path, 'utf8');
  if (!source.includes(testName)) {
    addError('TRACE-021', caseId + ' の実テスト名が見つかりません: ' + trimmed);
  }
}

let plan;
let cases;
let acceptanceSource;
try {
  plan = readJson(planPath, 'テスト計画');
  cases = readJson(casesPath, '確認ケース');
  acceptanceSource = readFileSync(acceptancePath, 'utf8');
} catch (error) {
  console.error('ERROR TRACE-000: ' + error.message);
  process.exit(2);
}

const knownAcceptanceIds = new Set();
const acceptanceIdCounts = new Map();
for (const match of acceptanceSource.matchAll(/AC-LOGIN-[FSQ][0-9]{2}/g)) {
  const acceptanceId = match[0];
  acceptanceIdCounts.set(acceptanceId, (acceptanceIdCounts.get(acceptanceId) ?? 0) + 1);
  knownAcceptanceIds.add(acceptanceId);
}
if (knownAcceptanceIds.size === 0) {
  addError('TRACE-016', '受け入れ条件.md に AC-LOGIN-<F|S|Q>NN 形式のIDがありません。');
}
for (const [acceptanceId, count] of acceptanceIdCounts) {
  if (count > 1) {
    addError('TRACE-016', '受け入れ条件IDが重複しています: ' + acceptanceId);
  }
}

if (!isObject(plan)) addError('TRACE-001', 'テスト計画のルートはオブジェクトが必要です。');
if (!isPlanId(plan.planId))
  addError('TRACE-001', 'テスト計画の planId が TP-LOGIN-NNN 形式ではありません。');
if (!Number.isInteger(plan.version) || plan.version < 1)
  addError('TRACE-001', 'テスト計画の version は1以上の整数が必要です。');
if (!isText(plan.title)) addError('TRACE-001', 'テスト計画の title が未設定です。');
if (!isText(plan.scope)) addError('TRACE-001', 'テスト計画の scope が未設定です。');

const obligations = new Map();
if (!Array.isArray(plan.obligations)) {
  addError('TRACE-002', 'テスト計画の obligations は配列が必要です。');
} else {
  for (const [index, obligation] of plan.obligations.entries()) {
    if (!isObject(obligation)) {
      addError('TRACE-002', 'obligations[' + index + '] はオブジェクトが必要です。');
      continue;
    }
    if (!isPlanId(obligation.id)) {
      addError(
        'TRACE-002',
        'obligations[' + index + '] の id が TP-LOGIN-NNN 形式ではありません。',
      );
      continue;
    }
    if (obligations.has(obligation.id)) {
      addError('TRACE-002', '計画項目IDが重複しています: ' + obligation.id);
      continue;
    }
    if (!isText(obligation.title))
      addError('TRACE-002', obligation.id + ' の title が未設定です。');
    const obligationViewpoints = requireTextArray(
      obligation.viewpointIds,
      'TRACE-003',
      obligation.id + ' の viewpointIds',
    );
    if (!Number.isInteger(obligation.minCases) || obligation.minCases < 1) {
      addError('TRACE-003', obligation.id + ' の minCases は1以上の整数が必要です。');
    }
    obligations.set(obligation.id, {
      id: obligation.id,
      viewpointIds: obligationViewpoints,
      minCases: obligation.minCases,
      caseIds: [],
    });
  }
}

const viewpointIds = new Set();
if (!Array.isArray(cases.viewpointCoverage)) {
  addError('TRACE-004', 'cases.json の viewpointCoverage は配列が必要です。');
} else {
  for (const viewpoint of cases.viewpointCoverage) {
    if (!isObject(viewpoint) || !isText(viewpoint.id)) {
      addError('TRACE-004', 'viewpointCoverage に id のない要素があります。');
      continue;
    }
    if (viewpointIds.has(viewpoint.id))
      addError('TRACE-004', '観点IDが重複しています: ' + viewpoint.id);
    viewpointIds.add(viewpoint.id);
  }
}

const caseEntries = [];
const caseIds = new Set();
if (!Array.isArray(cases.cases)) {
  addError('TRACE-010', 'cases.json の cases は配列が必要です。');
} else {
  for (const [index, caseValue] of cases.cases.entries()) {
    if (!isObject(caseValue)) {
      addError('TRACE-010', 'cases[' + index + '] はオブジェクトが必要です。');
      continue;
    }
    if (!isCaseId(caseValue.id)) {
      addError('TRACE-010', 'cases[' + index + '] の id が LOGIN-TC-NNN 形式ではありません。');
      continue;
    }
    if (caseIds.has(caseValue.id)) {
      addError('TRACE-010', 'ケースIDが重複しています: ' + caseValue.id);
      continue;
    }
    caseIds.add(caseValue.id);
    if (!isText(caseValue.title)) addError('TRACE-011', caseValue.id + ' の title が未設定です。');
    if (!['未実行', '実行済み', '対象外'].includes(caseValue.execution)) {
      addError(
        'TRACE-012',
        caseValue.id + ' の execution が不正です: ' + String(caseValue.execution),
      );
    }
    if (!['未判定', '合格', '不合格', '対象外'].includes(caseValue.verdict)) {
      addError('TRACE-012', caseValue.id + ' の verdict が不正です: ' + String(caseValue.verdict));
    }
    if (!['選定', '保留', '対象外'].includes(caseValue.selectionStatus)) {
      addError(
        'TRACE-012',
        caseValue.id + ' の selectionStatus が不正です: ' + String(caseValue.selectionStatus),
      );
    }
    const casePlanIds = requireTextArray(
      caseValue.planItemIds,
      'TRACE-013',
      caseValue.id + ' の planItemIds',
    );
    for (const planId of casePlanIds) {
      if (!obligations.has(planId))
        addError('TRACE-013', caseValue.id + ' が存在しない計画項目を参照しています: ' + planId);
    }
    const caseViewpointIds = requireTextArray(
      caseValue.viewpointIds,
      'TRACE-014',
      caseValue.id + ' の viewpointIds',
    );
    for (const viewpointId of caseViewpointIds) {
      if (!viewpointIds.has(viewpointId))
        addError('TRACE-014', caseValue.id + ' が存在しない観点を参照しています: ' + viewpointId);
    }
    const designSources = requireTextArray(
      caseValue.designSources,
      'TRACE-018',
      caseValue.id + ' の designSources',
    );
    for (const source of designSources) checkDesignSource(source, caseValue.id);
    const caseAcceptanceIds = requireTextArray(
      caseValue.acceptanceIds,
      'TRACE-015',
      caseValue.id + ' の acceptanceIds',
    );
    const seenAcceptanceIds = new Set();
    for (const acceptanceId of caseAcceptanceIds) {
      if (!knownAcceptanceIds.has(acceptanceId)) {
        addError(
          'TRACE-015',
          caseValue.id + ' が存在しない受入条件を参照しています: ' + acceptanceId,
        );
      }
      if (seenAcceptanceIds.has(acceptanceId)) {
        addError('TRACE-015', caseValue.id + ' の acceptanceIds が重複しています: ' + acceptanceId);
      }
      seenAcceptanceIds.add(acceptanceId);
    }
    if (typeof caseValue.testImplementationId !== 'string') {
      addError('TRACE-021', caseValue.id + ' の testImplementationId は文字列が必要です。');
    } else if (['未作成', '未実行', ''].includes(caseValue.testImplementationId.trim())) {
      addWarning('TRACE-021', caseValue.id + ' に実テストが登録されていません。');
    } else {
      for (const reference of caseValue.testImplementationId.split(';')) {
        checkTestReference(reference, caseValue.id);
      }
    }
    if (caseValue.execution === '実行済み' && !isText(caseValue.resultEvidence)) {
      addError('TRACE-022', caseValue.id + ' は実行済みですが resultEvidence がありません。');
    }
    if (caseValue.execution === '未実行' && isText(caseValue.resultEvidence)) {
      addWarning('TRACE-022', caseValue.id + ' は未実行ですが resultEvidence があります。');
    }
    if (caseValue.verdict === '合格' && caseValue.execution !== '実行済み') {
      addError('TRACE-022', caseValue.id + ' は合格ですが実行済みではありません。');
    }
    if (!isText(caseValue.level))
      addWarning('TRACE-023', caseValue.id + ' の level が未設定です。');
    if (!isText(caseValue.category))
      addWarning('TRACE-023', caseValue.id + ' の category が未設定です。');
    for (const planId of casePlanIds) {
      const obligation = obligations.get(planId);
      if (obligation) obligation.caseIds.push(caseValue.id);
    }
    caseEntries.push({
      id: caseValue.id,
      planIds: casePlanIds,
      viewpointIds: caseViewpointIds,
      acceptanceIds: caseAcceptanceIds,
    });
  }
}

for (const obligation of obligations.values()) {
  if (obligation.caseIds.length === 0) {
    addError('TRACE-005', obligation.id + ' に対応するケースがありません。');
    continue;
  }
  if (Number.isInteger(obligation.minCases) && obligation.caseIds.length < obligation.minCases) {
    addError(
      'TRACE-005',
      obligation.id +
        ' のケース数が不足しています: ' +
        obligation.caseIds.length +
        ' / ' +
        obligation.minCases,
    );
  }
  for (const viewpointId of obligation.viewpointIds) {
    if (!viewpointIds.has(viewpointId)) {
      addError('TRACE-006', obligation.id + ' が存在しない観点を参照しています: ' + viewpointId);
      continue;
    }
    const covered = caseEntries.some(
      (entry) => entry.planIds.includes(obligation.id) && entry.viewpointIds.includes(viewpointId),
    );
    if (!covered)
      addError(
        'TRACE-006',
        obligation.id + ' の観点 ' + viewpointId + ' を確認するケースがありません。',
      );
  }
}

for (const entry of caseEntries) {
  for (const viewpointId of entry.viewpointIds) {
    const coveredByPlan = entry.planIds.some((planId) => {
      const obligation = obligations.get(planId);
      return obligation ? obligation.viewpointIds.includes(viewpointId) : false;
    });
    if (!coveredByPlan)
      addError(
        'TRACE-007',
        entry.id + ' の観点 ' + viewpointId + ' がどの計画項目にも含まれていません。',
      );
  }
}

if (Array.isArray(cases.viewpointCoverage)) {
  for (const viewpoint of cases.viewpointCoverage) {
    if (!isObject(viewpoint) || !isText(viewpoint.status) || !viewpoint.status.startsWith('該当'))
      continue;
    const included = [...obligations.values()].some((obligation) =>
      obligation.viewpointIds.includes(viewpoint.id),
    );
    if (!included)
      addError('TRACE-008', '観点 ' + viewpoint.id + ' がテスト計画に含まれていません。');
  }
}

for (const acceptanceId of knownAcceptanceIds) {
  if (!acceptanceId.startsWith('AC-LOGIN-F') && !acceptanceId.startsWith('AC-LOGIN-S')) {
    continue;
  }
  const covered = caseEntries.some((entry) => entry.acceptanceIds.includes(acceptanceId));
  if (!covered) {
    addError('TRACE-017', '受入条件 ' + acceptanceId + ' を確認するケースがありません。');
  }
}

console.log(
  'テスト計画・ケース検査: 計画 ' +
    obligations.size +
    '件 / ケース ' +
    caseEntries.length +
    '件 / 受入条件 ' +
    knownAcceptanceIds.size +
    '件',
);
for (const error of errors) console.error('ERROR ' + error.code + ': ' + error.message);
for (const warning of warnings) console.warn('WARN ' + warning.code + ': ' + warning.message);
console.log(
  '結果: ' +
    (errors.length === 0 ? 'PASS' : 'FAIL') +
    '（エラー ' +
    errors.length +
    '件、警告 ' +
    warnings.length +
    '件）',
);
process.exit(errors.length === 0 ? 0 : 1);
