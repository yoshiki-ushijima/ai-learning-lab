import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { ReportSave } from '../src/types';

type MockResponseInput = {
  ok: boolean;
  status: number;
  body?: unknown;
  jsonReject?: boolean;
};

function mockResponse(input: MockResponseInput): Response {
  return {
    ok: input.ok,
    status: input.status,
    json: input.jsonReject
      ? vi.fn().mockRejectedValue(new Error('invalid json'))
      : vi.fn().mockResolvedValue(input.body),
  } as unknown as Response;
}

function reportSave(): ReportSave {
  return {
    reportDate: '2026-12-28',
    holidayType: 'WORKDAY',
    startTime: '09:00',
    endTime: '18:00',
    remarks: 'test',
    workItems: [{ projectId: 'P1', workCategoryId: 'C1', workMinutes: 480 }],
  };
}

describe('api client', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    // fetch呼び出しを毎回モックする。
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('initializes csrf token with default and custom header names', async () => {
    // CSRFヘッダー名の既定値と上書きを確認する。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: { token: 't1' } }))
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { reportId: 'r1', reportDate: '2026-12-28' },
      }));

    await api.initializeCsrf();
    await api.createReport(reportSave());
    const defaultHeader = (fetchMock.mock.calls[1][1].headers as Headers).get('X-XSRF-TOKEN');
    expect(defaultHeader).toBe('t1');

    fetchMock
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { token: 't2', headerName: 'X-CSRF-TOKEN' },
      }))
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { reportId: 'r2', reportDate: '2026-12-29' },
      }));

    await api.initializeCsrf();
    await api.createReport({ ...reportSave(), reportDate: '2026-12-29' });
    const customHeader = (fetchMock.mock.calls[3][1].headers as Headers).get('X-CSRF-TOKEN');
    expect(customHeader).toBe('t2');
  });

  it('adds expected user and csrf headers after login', async () => {
    // ログイン後の保護ヘッダー付与を確認する。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { userId: 'u1', employeeId: 'E1', loginId: 'l1', userName: 'name', role: 'EMPLOYEE' },
      }))
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { token: 'csrf-token', headerName: 'X-CSRF-TOKEN' },
      }))
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { reportId: 'r1', reportDate: '2026-12-28' },
      }));

    await api.login('login', 'password');
    await api.createReport(reportSave());

    const [, createInit] = fetchMock.mock.calls[2] as [string, RequestInit];
    const headers = createInit.headers as Headers;
    expect(headers.get('X-Expected-User-Id')).toBe('u1');
    expect(headers.get('X-CSRF-TOKEN')).toBe('csrf-token');
    expect(headers.get('Content-Type')).toBe('application/json');
    expect(createInit.credentials).toBe('same-origin');
    expect(createInit.cache).toBe('no-store');
  });

  it('returns null for currentUser on 401 without triggering expiry handler', async () => {
    // /api/auth/me の401は未ログイン扱いにする。
    vi.resetModules();
    const api = await import('../src/api');
    const expiredSpy = vi.fn();
    api.onSessionExpired(expiredSpy);
    fetchMock.mockResolvedValueOnce(mockResponse({
      ok: false,
      status: 401,
      body: { code: 'UNAUTHORIZED', message: 'not logged in' },
    }));

    await expect(api.currentUser()).resolves.toBeNull();
    expect(expiredSpy).not.toHaveBeenCalled();
  });

  it('notifies session expiry for protected api 401', async () => {
    // 認証済みAPIの401で失効通知する。
    vi.resetModules();
    const api = await import('../src/api');
    const expiredSpy = vi.fn();
    api.onSessionExpired(expiredSpy);
    fetchMock.mockResolvedValueOnce(mockResponse({
      ok: false,
      status: 401,
      body: { code: 'UNAUTHORIZED', message: 'session expired' },
    }));

    await expect(api.masterData()).rejects.toMatchObject({ status: 401 });
    expect(expiredSpy).toHaveBeenCalledWith('session expired');
  });

  it('notifies session expiry when user changed response arrives', async () => {
    // 409/SESSION_USER_CHANGED でも失効通知する。
    vi.resetModules();
    const api = await import('../src/api');
    const expiredSpy = vi.fn();
    api.onSessionExpired(expiredSpy);
    fetchMock.mockResolvedValueOnce(mockResponse({
      ok: false,
      status: 409,
      body: { code: 'SESSION_USER_CHANGED', message: 'changed' },
    }));

    await expect(api.searchOptions()).rejects.toMatchObject({ status: 409 });
    expect(expiredSpy).toHaveBeenCalledWith('changed');
  });

  it('uses fallback error body when json parsing fails', async () => {
    // エラーボディが壊れていても既定文言を返す。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock.mockResolvedValueOnce(mockResponse({
      ok: false,
      status: 500,
      jsonReject: true,
    }));

    await expect(api.masterData()).rejects.toMatchObject({
      status: 500,
      body: { code: 'API_ERROR', message: '要求を処理できませんでした。' },
      message: '要求を処理できませんでした。',
    });
  });

  it('aborts stale response when request generation changed', async () => {
    // 遷移後の古い応答はAbortError扱いにする。
    vi.resetModules();
    const api = await import('../src/api');
    let resolveFetch: (value: Response) => void = () => undefined;
    fetchMock.mockImplementationOnce(() => new Promise<Response>((resolve) => { resolveFetch = resolve; }));

    class FakeDOMException extends Error {
      constructor(message: string, public readonly name: string) {
        super(message);
      }
    }
    vi.stubGlobal('DOMException', FakeDOMException);

    const pending = api.masterData();
    api.invalidateRequests();
    resolveFetch(mockResponse({ ok: true, status: 200, body: { projects: [], workCategories: [], holidayTypes: [] } }));

    await expect(pending).rejects.toBeInstanceOf(FakeDOMException);
    await expect(pending).rejects.toMatchObject({ name: 'AbortError' });
  });

  it('clears session identity and csrf after successful logout', async () => {
    // ログアウト成功後は保護ヘッダーを付けない。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { userId: 'u1', employeeId: 'E1', loginId: 'l1', userName: 'name', role: 'EMPLOYEE' },
      }))
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: { token: 'csrf' } }))
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 204 }))
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { reportId: 'r1', reportDate: '2026-12-28' },
      }));

    await api.login('login', 'password');
    await api.logout();
    await api.createReport(reportSave());

    const headers = fetchMock.mock.calls[3][1].headers as Headers;
    expect(headers.get('X-Expected-User-Id')).toBeNull();
    expect(headers.get('X-XSRF-TOKEN')).toBeNull();
  });

  it('clears session identity even when logout returns 401', async () => {
    // 401ログアウトでも状態は破棄する。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { userId: 'u1', employeeId: 'E1', loginId: 'l1', userName: 'name', role: 'EMPLOYEE' },
      }))
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: { token: 'csrf' } }))
      .mockResolvedValueOnce(mockResponse({
        ok: false,
        status: 401,
        body: { code: 'UNAUTHORIZED', message: 'already expired' },
      }))
      .mockResolvedValueOnce(mockResponse({
        ok: true,
        status: 200,
        body: { reportId: 'r1', reportDate: '2026-12-28' },
      }));

    await api.login('login', 'password');
    await expect(api.logout()).rejects.toMatchObject({ status: 401 });
    await api.createReport(reportSave());

    const headers = fetchMock.mock.calls[3][1].headers as Headers;
    expect(headers.get('X-Expected-User-Id')).toBeNull();
    expect(headers.get('X-XSRF-TOKEN')).toBeNull();
  });

  it('builds search query and supports both list response shapes', async () => {
    // 検索結果の2形式を受け取れることを確認する。
    vi.resetModules();
    const api = await import('../src/api');
    const criteria = {
      month: '2026-12',
      from: '2026-12-01',
      to: '',
      employeeId: '',
      groupId: 'G001',
      status: '',
      holidayType: '',
    } as const;
    fetchMock
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: [] }))
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: { reports: [] } }));

    await expect(api.searchReports({ ...criteria })).resolves.toEqual([]);
    await expect(api.searchReports({ ...criteria })).resolves.toEqual([]);

    const [path] = fetchMock.mock.calls[0] as [string];
    const params = new URLSearchParams(path.split('?')[1]);
    expect(path.startsWith('/api/daily-reports?')).toBe(true);
    expect(params.get('month')).toBe('2026-12');
    expect(params.get('from')).toBe('2026-12-01');
    expect(params.get('groupId')).toBe('G001');
    expect(params.get('to')).toBeNull();
  });

  it('returns null for reportByDate on 404 and throws for other errors', async () => {
    // 日付検索は404のみnullへ変換する。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock
      .mockResolvedValueOnce(mockResponse({ ok: false, status: 404, body: { code: 'NOT_FOUND', message: 'none' } }))
      .mockResolvedValueOnce(mockResponse({ ok: false, status: 500, body: { code: 'ERR', message: 'boom' } }));

    await expect(api.reportByDate('2026-12-28')).resolves.toBeNull();
    await expect(api.reportByDate('2026-12-29')).rejects.toMatchObject({ status: 500 });
  });

  it('encodes report ids for detail and update endpoints', async () => {
    // ID中の記号をURLエンコードして呼び出す。
    vi.resetModules();
    const api = await import('../src/api');
    fetchMock
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: { reportId: 'A/B C' } }))
      .mockResolvedValueOnce(mockResponse({ ok: true, status: 200, body: { reportId: 'A/B C' } }));

    await api.reportById('A/B C');
    await api.updateReport('A/B C', reportSave());

    expect(fetchMock.mock.calls[0][0]).toBe('/api/daily-reports/A%2FB%20C');
    expect(fetchMock.mock.calls[1][0]).toBe('/api/daily-reports/A%2FB%20C');
    expect((fetchMock.mock.calls[1][1].headers as Headers).get('Content-Type')).toBe('application/json');
  });
});
