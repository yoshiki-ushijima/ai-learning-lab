import './style.css';
import * as api from './api';
import {
  currentMonth, displayDateTime, durationToMinutes, formatDate, isoDateInMonth,
  minutesToDuration, minutesToTime, monthBounds, todayIso,
} from './format';
import { clearProtectedState, loadSearchState, reportIsEditable, saveSearchState } from './state';
import type {
  AuthUser, DailyReport, HolidayType, MasterData, ReportSave, ReportSummary,
  SearchCriteria, SearchOptions, WorkItem,
} from './types';

const app = document.querySelector<HTMLDivElement>('#app')!;
let user: AuthUser | null = null;
let master: MasterData | null = null;
let rendering = 0;

const STATUS_NAMES = { DRAFT: '下書き', PENDING: '承認待ち', REJECTED: '差戻し', APPROVED: '承認済み' };
const FIELD_NAMES: Record<string, string> = {
  body: 'リクエスト内容', loginId: 'ログインID', password: 'パスワード',
  reportDate: '日付', holidayType: '休日区分', startTime: '開始時刻', endTime: '終了時刻',
  remarks: '備考', workItems: '作業明細', projectId: '案件', workCategoryId: '作業分類',
  workMinutes: '作業時間', month: '表示月', from: '開始日', to: '終了日',
  employeeId: '社員', groupId: 'グループ', status: '承認状態', breakTypeId: '休憩区分',
  workTimeTypeId: '勤務区分',
};

/** HTMLへ安全に挿入できるよう特殊文字をエスケープする。 */
function escapeHtml(value: unknown): string {
  return String(value ?? '').replace(/[&<>"']/g, (character) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[character]!));
}

/** 画面表示用のエラーメッセージを返す。 */
function errorText(error: unknown): string {
  return error instanceof api.ApiError ? error.message : '通信または処理に失敗しました。再度お試しください。';
}

/** API項目名を画面表示用の日本語名へ変換する。 */
function fieldName(field: string): string {
  if (field.startsWith('workItems[')) {
    const suffix = field.replace(/^workItems\[\d+\]\./, '');
    return `作業明細（${fieldName(suffix)}）`;
  }
  return FIELD_NAMES[field] ?? field;
}

/** APIの項目別検証エラーを表示文字列にする。 */
function fieldError(message: unknown): string {
  if (!(message instanceof api.ApiError)) return '';
  if (message.body.errors?.length) {
    return message.body.errors.map((error) => `${fieldName(error.field)}: ${error.message}`).join('\n');
  }
  return message.body.fields
    ? Object.entries(message.body.fields).map(([field, text]) => `${fieldName(field)}: ${text}`).join('\n')
    : '';
}

/** 共通ヘッダーと画面内容からページHTMLを構築する。 */
function layout(title: string, content: string, back = ''): string {
  return `
    <header class="site-header">
      <div><strong>日報管理システム</strong><span class="user-chip">${escapeHtml(user?.userName)} / ${escapeHtml(roleName())}</span></div>
      ${user ? '<button id="logout-button" class="button button-secondary" type="button">ログアウト</button>' : ''}
    </header>
    <main class="container">
      ${back ? `<a class="back-link" href="${back}">← 戻る</a>` : ''}
      <div class="title-row"><div><p class="eyebrow">日報管理</p><h1>${escapeHtml(title)}</h1></div></div>
      ${content}
    </main>`;
}

/** 利用者の権限を日本語名称に変換する。 */
function roleName(): string {
  return user?.role === 'EMPLOYEE' ? '社員' : user?.role === 'MANAGER' ? '上長' : user?.role === 'ADMIN' ? '管理者' : '';
}

/** 共通ヘッダーのログアウト操作を関連付ける。 */
function bindHeader(): void {
  document.querySelector('#logout-button')?.addEventListener('click', async () => {
    const button = document.querySelector<HTMLButtonElement>('#logout-button')!;
    button.disabled = true;
    try {
      await api.logout();
      expireSession(false);
    } catch (error) {
      button.disabled = false;
      if (error instanceof api.ApiError && error.status === 401) return;
      const banner = document.createElement('div');
      banner.className = 'alert alert-error';
      banner.setAttribute('role', 'alert');
      banner.textContent = 'ログアウトに失敗しました。通信状態を確認して再度お試しください。';
      document.querySelector('main')?.prepend(banner);
    }
  });
}

/** 認証情報を破棄してログイン画面へ戻す。 */
function expireSession(showMessage = true, customMessage = ''): void {
  rendering += 1;
  user = null;
  master = null;
  clearProtectedState();
  api.invalidateRequests();
  api.clearSessionIdentity();
  history.replaceState(null, '', '#/login');
  renderLogin(showMessage ? (customMessage || 'セッションの有効期限が切れました。再ログインしてください。') : '');
}

api.onSessionExpired((message) => expireSession(true, message));

/** 認証状態を初期化して最初の画面へ遷移する。 */
async function initialize(): Promise<void> {
  try {
    await api.initializeCsrf();
    user = await api.currentUser();
  } catch {
    user = null;
  }
  if (!user) {
    history.replaceState(null, '', '#/login');
    renderLogin();
    return;
  }
  await route();
}

/** 現在の利用者と権限の変更を確認する。 */
async function refreshIdentity(): Promise<void> {
  if (!user) return;
  try {
    const latest = await api.currentUser();
    if (!latest || latest.userId !== user.userId || latest.role !== user.role) {
      expireSession(true, '利用者または権限が変更されました。再ログインしてください。');
    } else {
      user = latest;
    }
  } catch (error) {
    if (!(error instanceof api.ApiError && error.status === 401)) return;
  }
}

/** 指定した画面へハッシュ遷移する。 */
function navigate(path: string): void {
  if (location.hash === `#${path}`) void route();
  else location.hash = path;
}

/** URLハッシュに応じた画面を表示する。 */
async function route(): Promise<void> {
  api.invalidateRequests();
  rendering += 1;
  const hash = location.hash.slice(1) || '/search';
  if (!user && hash !== '/login') return expireSession(false);
  if (hash === '/login') return renderLogin();
  if (hash === '/search') return renderSearch();
  if (hash.startsWith('/reports/new')) return renderReportForm(null);
  const match = hash.match(/^\/reports\/([^/]+)(\/edit)?$/);
  if (match) {
    if (match[2]) return renderReportForm(decodeURIComponent(match[1]));
    return renderDetail(decodeURIComponent(match[1]));
  }
  navigate('/search');
}

/** ログイン画面を表示して認証操作を関連付ける。 */
function renderLogin(message = ''): void {
  app.innerHTML = `
    <main class="login-shell">
      <section class="card login-card" aria-labelledby="login-title">
        <p class="eyebrow">日報管理システム</p><h1 id="login-title">ログイン</h1>
        <p class="lead">登録済みのログインIDとパスワードを入力してください。</p>
        <div id="login-message" class="alert ${message ? 'alert-warning' : 'hidden'}" role="alert">${escapeHtml(message)}</div>
        <form id="login-form" novalidate>
          <label for="login-id">ログインID</label>
          <input id="login-id" name="loginId" maxlength="80" autocomplete="username" inputmode="text" required aria-describedby="login-id-help" />
          <small id="login-id-help">半角英数字と「-」「_」「.」</small>
          <label for="password">パスワード</label>
          <input id="password" name="password" type="password" maxlength="72" autocomplete="current-password" required />
          <button id="login-submit" class="button button-primary" type="submit">ログイン</button>
        </form>
      </section>
    </main>`;
  const form = document.querySelector<HTMLFormElement>('#login-form')!;
  const idInput = document.querySelector<HTMLInputElement>('#login-id')!;
  const passwordInput = document.querySelector<HTMLInputElement>('#password')!;
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const button = document.querySelector<HTMLButtonElement>('#login-submit')!;
    button.disabled = true;
    const messageElement = document.querySelector<HTMLDivElement>('#login-message')!;
    messageElement.classList.add('hidden');
    try {
      await api.initializeCsrf();
      user = await api.login(idInput.value, passwordInput.value);
      navigate('/search');
    } catch (error) {
      messageElement.textContent = errorText(error);
      messageElement.classList.remove('hidden');
      passwordInput.value = '';
      passwordInput.focus();
    } finally { button.disabled = false; }
  });
  idInput.focus();
}

/** マスターデータを取得して再利用する。 */
async function loadMaster(): Promise<MasterData> {
  master ??= await api.masterData();
  return master;
}

/** 検索条件と日報カレンダーまたは一覧を表示する。 */
async function renderSearch(): Promise<void> {
  const generation = ++rendering;
  const saved = loadSearchState();
  const criteria: SearchCriteria = saved?.criteria ?? {
    month: currentMonth(), from: '', to: '', employeeId: '', groupId: '', status: '', holidayType: '',
  };
  app.innerHTML = layout('日報カレンダー・一覧', '<div class="loading" role="status">読み込み中...</div>');
  bindHeader();
  try {
    const [data, options, reports] = await Promise.all([
      loadMaster(), user!.role === 'EMPLOYEE' ? Promise.resolve<SearchOptions>({ groups: [], employees: [] }) : api.searchOptions(),
      api.searchReports(criteria),
    ]);
    if (generation !== rendering) return;
    const groupFilter = user!.role === 'EMPLOYEE' ? '' : `
      <label>グループ<select name="groupId"><option value="">すべて</option>${options.groups.map((item) => `<option value="${escapeHtml(item.id)}" ${criteria.groupId === item.id ? 'selected' : ''}>${escapeHtml(item.name)}</option>`).join('')}</select></label>`;
    app.innerHTML = layout('日報カレンダー・一覧', `
      <section class="card">
        <form id="search-form" class="filter-grid">
          <label>表示月<input name="month" type="month" value="${escapeHtml(criteria.month)}" required></label>
          <label>開始日<input name="from" type="date" value="${escapeHtml(criteria.from)}"></label>
          <label>終了日<input name="to" type="date" value="${escapeHtml(criteria.to)}"></label>
          ${groupFilter}
          <label>社員<select name="employeeId"><option value="">すべて</option>${options.employees.map((item) => `<option value="${escapeHtml(item.id)}" ${criteria.employeeId === item.id ? 'selected' : ''}>${escapeHtml(item.name)} (${escapeHtml(item.id)})</option>`).join('')}</select></label>
          <label>承認状態<select name="status"><option value="">すべて</option>${Object.entries(STATUS_NAMES).map(([value, name]) => `<option value="${value}" ${criteria.status === value ? 'selected' : ''}>${name}</option>`).join('')}</select></label>
          <label>休日区分<select name="holidayType"><option value="">すべて</option>${data.holidayTypes.map((item) => `<option value="${escapeHtml(item.id)}" ${criteria.holidayType === item.id ? 'selected' : ''}>${escapeHtml(item.name)}</option>`).join('')}</select></label>
          <button class="button button-primary" type="submit">検索</button>
        </form>
        <div id="search-error" class="alert alert-error hidden" role="alert"></div>
      </section>
      <div class="view-tabs" role="tablist" aria-label="表示切替">
        <button type="button" role="tab" data-view="calendar">カレンダー</button>
        <button type="button" role="tab" data-view="list">一覧</button>
      </div>
      <div id="report-calendar" class="card">${calendarMarkup(criteria.month, reports, !criteria.from && !criteria.to && !criteria.employeeId && !criteria.groupId && !criteria.status && !criteria.holidayType)}</div>
      <div id="report-list" class="card hidden">${listMarkup(reports)}</div>
    `);
    bindHeader();
    bindSearch(criteria, saved?.view ?? 'calendar');
    if (saved?.scrollY) window.requestAnimationFrame(() => window.scrollTo({ top: saved.scrollY }));
  } catch (error) {
    if (generation === rendering) app.innerHTML = layout('日報カレンダー・一覧', `<div class="alert alert-error" role="alert">${escapeHtml(errorText(error))}</div>`);
    bindHeader();
  }
}

/** 指定月の日報カレンダーHTMLを生成する。 */
function calendarMarkup(month: string, reports: ReportSummary[], unfilteredSearch: boolean): string {
  const { from, to } = monthBounds(month);
  const reportByDate = new Map(reports.map((report) => [report.reportDate, report]));
  const first = new Date(`${month}-01T00:00:00`);
  const days = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
  const cells: string[] = [];
  for (let day = 1; day <= days; day += 1) {
    const date = isoDateInMonth(month, day);
    const report = reportByDate.get(date);
    const filteredOut = date < from || date > to;
    let action = '<span class="empty-day">未登録</span>';
    if (report) action = `<a class="report-day-link" href="#/reports/${encodeURIComponent(report.reportId)}"><strong>${escapeHtml(STATUS_NAMES[report.approvalStatus])}</strong><span>${minutesToDuration(report.workMinutes)}</span></a>`;
    else if (user?.role === 'EMPLOYEE' && !filteredOut && unfilteredSearch) action = `<a href="#/reports/new?date=${date}">未登録日を作成</a>`;
    cells.push(`<div class="day-cell ${report ? 'has-report' : ''}"><span class="day-number">${day}</span>${action}</div>`);
  }
  const blank = first.getDay();
  return `<h2>${month.replace('-', '年')}月</h2><div class="calendar"><span>日</span><span>月</span><span>火</span><span>水</span><span>木</span><span>金</span><span>土</span>${'<div class="day-blank"></div>'.repeat(blank)}${cells.join('')}</div>`;
}

/** 日報一覧の表HTMLを生成する。 */
function listMarkup(reports: ReportSummary[]): string {
  if (!reports.length) return '<h2>日報一覧</h2><p class="empty-state">条件に一致する日報はありません。</p>';
  return `<h2>日報一覧</h2><div class="table-scroll"><table><thead><tr><th>日付</th><th>社員</th><th>グループ</th><th>休日区分</th><th>実勤務</th><th>明細合計</th><th>状態</th></tr></thead><tbody>${reports.map((report) => `
    <tr><td><a href="#/reports/${encodeURIComponent(report.reportId)}">${formatDate(report.reportDate)}</a></td><td>${escapeHtml(report.employeeName)}</td><td>${escapeHtml(report.groupName)}</td><td>${escapeHtml(report.holidayTypeName ?? report.holidayType)}</td><td class="numeric">${minutesToDuration(report.workMinutes)}</td><td class="numeric">${minutesToDuration(report.workItems?.reduce((sum, item) => sum + item.workMinutes, 0) ?? report.workMinutes)}</td><td>${escapeHtml(STATUS_NAMES[report.approvalStatus])}</td></tr>`).join('')}</tbody></table></div>`;
}

/** 検索画面の表示切替、遷移、送信処理を関連付ける。 */
function bindSearch(criteria: SearchCriteria, initialView: 'calendar' | 'list'): void {
  const form = document.querySelector<HTMLFormElement>('#search-form')!;
  let currentView = initialView;
  /** カレンダーと一覧の表示を切り替えて状態を保存する。 */
  const setView = (view: 'calendar' | 'list') => {
    currentView = view;
    document.querySelector('#report-calendar')!.classList.toggle('hidden', view !== 'calendar');
    document.querySelector('#report-list')!.classList.toggle('hidden', view !== 'list');
    document.querySelectorAll<HTMLButtonElement>('[data-view]').forEach((button) => {
      const selected = button.dataset.view === view;
      button.setAttribute('aria-selected', String(selected)); button.classList.toggle('active', selected);
    });
    saveSearchState({ criteria, scrollY: window.scrollY, view });
  };
  setView(initialView);
  document.querySelectorAll<HTMLButtonElement>('[data-view]').forEach((button) => button.addEventListener('click', () => setView(button.dataset.view as 'calendar' | 'list')));
  document.querySelectorAll<HTMLAnchorElement>('#report-calendar a, #report-list a').forEach((link) => {
    link.addEventListener('click', () => saveSearchState({ criteria, scrollY: window.scrollY, view: currentView }));
  });
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const formData = new FormData(form);
    const next: SearchCriteria = {
      month: String(formData.get('month') ?? ''), from: String(formData.get('from') ?? ''),
      to: String(formData.get('to') ?? ''), employeeId: String(formData.get('employeeId') ?? ''),
      groupId: String(formData.get('groupId') ?? ''), status: String(formData.get('status') ?? '') as SearchCriteria['status'],
      holidayType: String(formData.get('holidayType') ?? '') as SearchCriteria['holidayType'],
    };
    saveSearchState({ criteria: next, scrollY: 0, view: initialView });
    await renderSearch();
  });
}

/** 指定した日報の詳細画面を表示する。 */
async function renderDetail(reportId: string): Promise<void> {
  const generation = ++rendering;
  app.innerHTML = layout('日報詳細', '<div class="loading">読み込み中...</div>', '#/search'); bindHeader();
  try {
    const report = await api.reportById(reportId);
    if (generation !== rendering) return;
    const editable = reportIsEditable(user!.role, report.employeeUserId === user!.userId, report.approvalStatus);
    app.innerHTML = layout('日報詳細', `
      <section class="card detail-card">
        <div class="status-banner"><strong>${escapeHtml(STATUS_NAMES[report.approvalStatus])}</strong><span>${editable ? '編集できます' : '参照のみ'}</span></div>
        <dl class="detail-grid">
          <div><dt>日付</dt><dd>${formatDate(report.reportDate)}</dd></div><div><dt>休日区分</dt><dd>${escapeHtml(report.holidayTypeName ?? report.holidayType)}</dd></div>
          <div><dt>社員</dt><dd>${escapeHtml(report.employeeName)} (${escapeHtml(report.employeeId)})</dd></div><div><dt>グループ</dt><dd>${escapeHtml(report.groupName)}</dd></div>
          <div><dt>勤務時間</dt><dd>${minutesToTime(report.startTimeMinutes)}〜${minutesToTime(report.endTimeMinutes)}</dd></div><div><dt>実勤務</dt><dd>${minutesToDuration(report.workMinutes)}</dd></div>
          <div><dt>通常勤務</dt><dd>${minutesToDuration(report.regularWorkMinutes)}</dd></div><div><dt>残業</dt><dd>${minutesToDuration(report.overtimeWorkMinutes)}</dd></div>
          <div><dt>深夜</dt><dd>${minutesToDuration(report.nightWorkMinutes)}</dd></div><div><dt>休憩</dt><dd>${minutesToDuration(report.breakMinutes)}</dd></div>
          <div><dt>休憩区分</dt><dd>${escapeHtml(report.breakTypeName ?? '—')}</dd></div><div><dt>勤務区分</dt><dd>${escapeHtml(report.workTimeTypeName ?? '—')}</dd></div>
        </dl>
        <h2>作業明細</h2>${itemsMarkup(report.workItems, true)}
        <h2>備考</h2><p class="remarks">${escapeHtml(report.remarks || '—')}</p>
        <h2>監査情報</h2><dl class="detail-grid">
          <div><dt>提出日時</dt><dd>${displayDateTime(report.submittedAt)}</dd></div><div><dt>承認者・日時</dt><dd>${escapeHtml(report.approverName ?? '—')} / ${displayDateTime(report.approvedAt)}</dd></div>
          <div><dt>差戻し者・日時</dt><dd>${escapeHtml(report.rejectorName ?? '—')} / ${displayDateTime(report.rejectedAt)}</dd></div><div><dt>差戻しコメント</dt><dd class="remarks">${escapeHtml(report.rejectComment || '—')}</dd></div>
        </dl>
        ${editable ? `<a class="button button-primary" href="#/reports/${encodeURIComponent(report.reportId)}/edit">編集する</a>` : ''}
      </section>`, '#/search');
    bindHeader();
  } catch (error) {
    if (generation === rendering) app.innerHTML = layout('日報詳細', `<div class="alert alert-error" role="alert">${escapeHtml(errorText(error))}</div>`, '#/search');
    bindHeader();
  }
}

/** 作業明細の表HTMLを生成する。 */
function itemsMarkup(items: WorkItem[], readOnly: boolean): string {
  if (!items.length) return '<p class="empty-state">作業明細はありません。</p>';
  return `<div class="table-scroll"><table><thead><tr><th>案件</th><th>作業分類</th><th>作業時間</th>${readOnly ? '' : '<th>操作</th>'}</tr></thead><tbody>${items.map((item) => `<tr><td>${escapeHtml(item.projectName ?? item.projectId)}</td><td>${escapeHtml(item.workCategoryName ?? item.workCategoryId)}</td><td>${minutesToDuration(item.workMinutes)}</td></tr>`).join('')}</tbody></table></div>`;
}

/** 日報の登録または編集画面を表示する。 */
async function renderReportForm(reportId: string | null): Promise<void> {
  if (!user || user.role !== 'EMPLOYEE') { navigate('/search'); return; }
  const generation = ++rendering;
  app.innerHTML = layout(reportId ? '日報編集' : '日報登録', '<div class="loading">読み込み中...</div>', '#/search'); bindHeader();
  try {
    const [data, existing] = await Promise.all([loadMaster(), reportId ? api.reportById(reportId) : Promise.resolve(null)]);
    if (generation !== rendering) return;
    if (existing && !reportIsEditable(user.role, existing.employeeUserId === user.userId, existing.approvalStatus)) throw new api.ApiError(409, { code: 'NOT_EDITABLE', message: 'この日報は編集できません。' });
    const queryDate = new URLSearchParams(location.hash.split('?')[1] ?? '').get('date');
    const reportDate = existing?.reportDate ?? queryDate ?? todayIso();
    const holidayType = existing?.holidayType ?? 'WORKDAY';
    const items = existing?.workItems ?? [{ projectId: '', workCategoryId: '', workMinutes: 0, displayOrder: 1 }];
    app.innerHTML = layout(reportId ? '日報編集' : '日報登録', `
      ${existing?.approvalStatus === 'REJECTED' ? `<div class="alert alert-warning" role="alert"><strong>差戻し:</strong> ${escapeHtml(existing.rejectComment ?? '差戻しコメントはありません。')}<br>${escapeHtml(existing.rejectorName ?? '')} ${displayDateTime(existing.rejectedAt)}</div>` : ''}
      <section class="card"><form id="report-form" novalidate>
        <div class="form-grid">
          <label>日付<input name="reportDate" type="date" value="${escapeHtml(reportDate)}" required ${existing ? 'readonly' : ''}></label>
          <label>休日区分<select id="holiday-type" name="holidayType" required>${data.holidayTypes.map((item) => `<option value="${escapeHtml(item.id)}" data-requires="${item.requiresWorkTime}" data-allows="${item.allowsWorkItems}" ${holidayType === item.id ? 'selected' : ''}>${escapeHtml(item.name)}</option>`).join('')}</select></label>
          <label>開始時刻<input id="start-time" name="startTime" type="time" value="${escapeHtml(existing ? (existing.startTime ?? minutesToTime(existing.startTimeMinutes)) : '')}" step="60"></label>
          <label>終了時刻<input id="end-time" name="endTime" type="time" value="${escapeHtml(existing ? (existing.endTime ?? minutesToTime(existing.endTimeMinutes)) : '')}" step="60"></label>
          <label class="span-2">備考<textarea name="remarks" maxlength="1000" rows="5">${escapeHtml(existing?.remarks ?? '')}</textarea></label>
        </div>
        <div class="config-strip"><strong>現在の保存設定</strong><span>社員: ${escapeHtml(user.userName)} / グループ: ${escapeHtml(user.groupName ?? '—')}</span><span>休憩区分: ${escapeHtml(user.breakTypeName ?? '—')} / 勤務区分: ${escapeHtml(user.workTimeTypeName ?? '—')}</span></div>
        <h2>作業明細</h2><div id="work-items">${workItemEditors(items, data)}</div>
        <button id="add-item" class="button button-secondary" type="button">明細を追加</button>
        <div id="form-error" class="alert alert-error hidden" role="alert"></div>
        <div class="form-actions"><button class="button button-primary" id="save-report" type="submit">保存</button><a class="button button-secondary" href="#/search">キャンセル</a></div>
      </form></section>
    `, '#/search');
    bindHeader(); bindReportForm(data, existing);
  } catch (error) {
    if (generation === rendering) app.innerHTML = layout(reportId ? '日報編集' : '日報登録', `<div class="alert alert-error">${escapeHtml(errorText(error))}</div>`, '#/search');
    bindHeader();
  }
}

/** 複数の作業明細入力欄を生成する。 */
function workItemEditors(items: WorkItem[], data: MasterData): string {
  return items.map((item, index) => workItemEditor(item, index + 1, data)).join('');
}

/** 単一の作業明細入力欄を生成する。 */
function workItemEditor(item: WorkItem, order: number, data: MasterData): string {
  return `<fieldset class="work-item" data-order="${order}"><legend>作業明細 ${order}</legend><div class="item-grid">
    <label>案件<select name="projectId" required><option value="">選択してください</option>${data.projects.map((project) => `<option value="${escapeHtml(project.id)}" ${item.projectId === project.id ? 'selected' : ''}>${escapeHtml(project.name)}</option>`).join('')}</select></label>
    <label>作業分類<select name="workCategoryId" required><option value="">選択してください</option>${data.workCategories.map((category) => `<option value="${escapeHtml(category.id)}" ${item.workCategoryId === category.id ? 'selected' : ''}>${escapeHtml(category.name)}</option>`).join('')}</select></label>
    <label>作業時間<input name="workDuration" value="${item.workMinutes ? minutesToDuration(item.workMinutes) : ''}" placeholder="例: 1:30 または 130" inputmode="numeric" required aria-describedby="duration-help-${order}"><small id="duration-help-${order}">H:mm、または130→1:30、5→0:05</small></label>
    <button class="button button-danger remove-item" type="button">削除</button>
  </div></fieldset>`;
}

/** 日報入力フォームの動的制御と保存処理を関連付ける。 */
function bindReportForm(data: MasterData, existing: DailyReport | null): void {
  const form = document.querySelector<HTMLFormElement>('#report-form')!;
  const itemsContainer = document.querySelector<HTMLDivElement>('#work-items')!;
  let nextOrder = itemsContainer.querySelectorAll('.work-item').length + 1;
  /** 休日区分に応じて入力欄の有効状態を更新する。 */
  const updateRules = () => {
    const selected = document.querySelector<HTMLSelectElement>('#holiday-type')!.selectedOptions[0];
    const requires = selected.dataset.requires === 'true';
    const allows = selected.dataset.allows === 'true';
    for (const input of document.querySelectorAll<HTMLInputElement>('#start-time, #end-time')) {
      input.required = requires; input.disabled = !allows || !requires && selected.value === 'PAID_LEAVE';
      if (input.disabled) input.value = '';
    }
    itemsContainer.querySelectorAll('select,input').forEach((element) => { (element as HTMLInputElement).disabled = !allows; });
    document.querySelector<HTMLButtonElement>('#add-item')!.disabled = !allows;
  };
  document.querySelector('#holiday-type')!.addEventListener('change', updateRules);
  document.querySelector('#add-item')!.addEventListener('click', () => {
    itemsContainer.insertAdjacentHTML('beforeend', workItemEditor({ projectId: '', workCategoryId: '', workMinutes: 0, displayOrder: nextOrder }, nextOrder, data));
    nextOrder += 1; bindRemoveButtons();
  });
  /** 作業明細の削除ボタンに削除処理を関連付ける。 */
  const bindRemoveButtons = () => itemsContainer.querySelectorAll<HTMLButtonElement>('.remove-item').forEach((button) => {
    button.onclick = () => { button.closest('fieldset')?.remove(); };
  });
  bindRemoveButtons(); updateRules();
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const saveButton = document.querySelector<HTMLButtonElement>('#save-report')!;
    const errorBox = document.querySelector<HTMLDivElement>('#form-error')!;
    errorBox.classList.add('hidden');
    saveButton.disabled = true;
    try {
      const formData = new FormData(form);
      const selectedHoliday = document.querySelector<HTMLSelectElement>('#holiday-type')!.selectedOptions[0];
      const workItems = selectedHoliday.dataset.allows === 'false'
        ? []
        : Array.from(itemsContainer.querySelectorAll<HTMLFieldSetElement>('.work-item')).map((fieldset) => {
          const durationInput = fieldset.querySelector<HTMLInputElement>('[name="workDuration"]')!;
          const minutes = durationToMinutes(durationInput.value);
          if (minutes == null) throw new api.ApiError(400, { code: 'INVALID_DURATION', message: '作業時間はH:mm形式、または時間分形式で1分以上を入力してください。' });
          return { projectId: String(fieldset.querySelector<HTMLSelectElement>('[name="projectId"]')!.value), workCategoryId: String(fieldset.querySelector<HTMLSelectElement>('[name="workCategoryId"]')!.value), workMinutes: minutes };
        });
      const startTime = String(formData.get('startTime') ?? '') || null;
      const endTime = String(formData.get('endTime') ?? '') || null;
      const payload: ReportSave = {
        reportDate: String(formData.get('reportDate')),
        holidayType: String(formData.get('holidayType')) as HolidayType,
        startTime, endTime, remarks: String(formData.get('remarks') ?? ''), workItems,
      };
      const report = existing ? await api.updateReport(existing.reportId, payload) : await api.createReport(payload);
      navigate(`/reports/${encodeURIComponent(report.reportId)}`);
    } catch (error) {
      const details = fieldError(error);
      errorBox.textContent = `${errorText(error)}${details ? `\n${details}` : ''}`;
      errorBox.classList.remove('hidden');
      errorBox.scrollIntoView({ block: 'nearest' });
    } finally { saveButton.disabled = false; }
  });
}

window.addEventListener('hashchange', () => void route());
window.addEventListener('focus', () => void refreshIdentity());
window.addEventListener('beforeunload', () => { if (location.hash === '#/search') window.scrollTo(0, window.scrollY); });
void initialize();
