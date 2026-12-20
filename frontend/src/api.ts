import type {
  ApiErrorBody, AuthUser, DailyReport, MasterData, ReportSave,
  ReportSummary, SearchCriteria, SearchOptions,
} from './types';

/** API応答の状態コードと本文を保持するエラーを表す。 */
export class ApiError extends Error {
  /** APIエラーを応答内容で初期化する。 */
  constructor(public readonly status: number, public readonly body: ApiErrorBody) {
    super(body.message);
  }
}

let csrfToken = '';
let csrfHeader = 'X-XSRF-TOKEN';
let expectedUserId = '';
let requestGeneration = 0;
let sessionExpiredHandler: ((message?: string) => void) | undefined;

/** セッション切れ時の通知処理を登録する。 */
export function onSessionExpired(handler: (message?: string) => void): void { sessionExpiredHandler = handler; }
/** 進行中の応答を無効化するため世代を更新する。 */
export function invalidateRequests(): void { requestGeneration += 1; }
/** 利用者識別情報とCSRFトークンを破棄する。 */
export function clearSessionIdentity(): void { expectedUserId = ''; csrfToken = ''; }

/** 共通ヘッダーとエラー処理を適用してAPI要求を実行する。 */
async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const generation = requestGeneration;
  const headers = new Headers(options.headers);
  if (!headers.has('Accept')) headers.set('Accept', 'application/json');
  if (expectedUserId && path.startsWith('/api/') && !path.startsWith('/api/auth/login')) headers.set('X-Expected-User-Id', expectedUserId);
  if (options.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
  if (options.method && !['GET', 'HEAD'].includes(options.method) && csrfToken) headers.set(csrfHeader, csrfToken);
  const response = await fetch(path, { ...options, headers, credentials: 'same-origin', cache: 'no-store' });
  if (generation !== requestGeneration) throw new DOMException('Aborted by navigation', 'AbortError');
  if (!response.ok) {
    const body = await response.json().catch(() => ({ code: 'API_ERROR', message: '要求を処理できませんでした。' }));
    if (response.status === 401 && !path.endsWith('/api/auth/login') && !path.endsWith('/api/auth/me')) sessionExpiredHandler?.(body.message);
    if (response.status === 409 && body.code === 'SESSION_USER_CHANGED') sessionExpiredHandler?.(body.message);
    throw new ApiError(response.status, body);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

/** API利用に必要なCSRF情報を取得する。 */
export async function initializeCsrf(): Promise<void> {
  const data = await request<{ token: string; headerName?: string }>('/api/auth/csrf');
  csrfToken = data.token;
  csrfHeader = data.headerName ?? 'X-XSRF-TOKEN';
}

/** 現在の認証利用者を取得する。 */
export async function currentUser(): Promise<AuthUser | null> {
  try {
    const authenticated = await request<AuthUser>('/api/auth/me');
    expectedUserId = authenticated.userId;
    return authenticated;
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      expectedUserId = '';
      return null;
    }
    throw error;
  }
}

/** 認証して利用者情報とCSRF情報を設定する。 */
export async function login(loginId: string, password: string): Promise<AuthUser> {
  const user = await request<AuthUser>('/api/auth/login', {
    method: 'POST', body: JSON.stringify({ loginId, password }),
  });
  expectedUserId = user.userId;
  await initializeCsrf();
  return user;
}

/** ログアウトしてセッション情報を破棄する。 */
export async function logout(): Promise<void> {
  try {
    await request<void>('/api/auth/logout', { method: 'POST' });
    invalidateRequests();
    expectedUserId = '';
    csrfToken = '';
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      invalidateRequests();
      expectedUserId = '';
      csrfToken = '';
    }
    throw error;
  }
}

/** 日報入力用のマスターデータを取得する。 */
export function masterData(): Promise<MasterData> { return request('/api/master-data'); }
/** 日報検索用の選択肢を取得する。 */
export function searchOptions(): Promise<SearchOptions> { return request('/api/daily-reports/options'); }

/** 検索条件に一致する日報を取得する。 */
export async function searchReports(criteria: SearchCriteria): Promise<ReportSummary[]> {
  const params = new URLSearchParams();
  Object.entries(criteria).forEach(([key, value]) => { if (value) params.set(key, value); });
  const result = await request<ReportSummary[] | { reports: ReportSummary[] }>(`/api/daily-reports?${params}`);
  return Array.isArray(result) ? result : result.reports;
}

/** IDを指定して日報詳細を取得する。 */
export function reportById(id: string): Promise<DailyReport> { return request(`/api/daily-reports/${encodeURIComponent(id)}`); }
/** 日付を指定して日報を取得し、未登録時はnullを返す。 */
export function reportByDate(date: string): Promise<DailyReport | null> {
  return request<DailyReport>(`/api/daily-reports/date/${encodeURIComponent(date)}`).catch((error) => {
    if (error instanceof ApiError && error.status === 404) return null;
    throw error;
  });
}
/** 新しい日報を登録する。 */
export function createReport(report: ReportSave): Promise<DailyReport> {
  return request('/api/daily-reports', { method: 'POST', body: JSON.stringify(report) });
}
/** 指定した日報を更新する。 */
export function updateReport(id: string, report: ReportSave): Promise<DailyReport> {
  return request(`/api/daily-reports/${encodeURIComponent(id)}`, { method: 'PUT', body: JSON.stringify(report) });
}
