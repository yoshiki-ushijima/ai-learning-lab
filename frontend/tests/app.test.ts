import { afterEach, describe, expect, it, vi } from 'vitest';
import { startApp } from '../src/app';
import type { LoginResult } from '../src/features/auth/infrastructure/login-api';
import type { CurrentUserResult } from '../src/features/auth/infrastructure/session-api';

function deps(
  session: CurrentUserResult | Promise<CurrentUserResult> = { kind: 'unauthenticated' },
  loginResult: LoginResult | Promise<LoginResult> = {
    kind: 'form',
    message: 'ログインIDまたはパスワードが正しくありません。',
  },
) {
  document.body.innerHTML = '<div id="app"></div>';
  const root = document.querySelector<HTMLElement>('#app')!;
  return {
    root,
    currentUser: vi.fn().mockReturnValue(session),
    login: vi.fn().mockImplementation(() => Promise.resolve(loginResult)),
    logout: vi.fn().mockResolvedValue(true),
  };
}

function submit(root: HTMLElement): void {
  root
    .querySelector('form')!
    .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
}

afterEach(() => {
  document.body.innerHTML = '';
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('application startup', () => {
  it('shows a loading state before the session check completes', () => {
    const { root, ...api } = deps(new Promise<CurrentUserResult>(() => {}));

    const started = startApp(root, api);
    started.catch(() => {});

    expect(root.textContent).toContain('読み込み中');
    expect(api.currentUser).toHaveBeenCalledOnce();
  });

  it('wires the default HTTP clients through login and logout', async () => {
    document.body.innerHTML = '<div id="app"></div>';
    const root = document.querySelector<HTMLElement>('#app')!;
    const fetchImpl = vi.fn<typeof fetch>().mockImplementation((url) => {
      if (url === '/api/auth/me') return Promise.resolve(new Response(null, { status: 401 }));
      if (url === '/api/auth/login') {
        return Promise.resolve(
          new Response(
            JSON.stringify({ userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' }),
            { status: 200, headers: { 'Content-Type': 'application/json' } },
          ),
        );
      }
      if (url === '/api/auth/csrf') {
        return Promise.resolve(
          new Response(JSON.stringify({ token: 'csrf-value' }), {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          }),
        );
      }
      if (url === '/api/auth/logout') return Promise.resolve(new Response(null, { status: 204 }));
      return Promise.resolve(new Response(null, { status: 500 }));
    });
    vi.stubGlobal('fetch', fetchImpl);

    await startApp(root);
    root.querySelector<HTMLInputElement>('#login-id')!.value = 'employee001';
    root.querySelector<HTMLInputElement>('#password')!.value = 'secret';
    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('h1')?.textContent).toBe('S-002 日報カレンダー・一覧');
    });
    root.querySelector<HTMLButtonElement>('[data-testid="logout"]')!.click();
    await vi.waitFor(() => {
      expect(root.querySelector('h1')?.textContent).toBe('S-001 ログイン画面');
    });
    expect(fetchImpl).toHaveBeenCalledWith(
      '/api/auth/logout',
      expect.objectContaining({
        method: 'POST',
        headers: { Accept: 'application/json', 'X-XSRF-TOKEN': 'csrf-value' },
      }),
    );
  });

  it('shows the S-002 placeholder when /me is authenticated', async () => {
    const { root, ...api } = deps({
      kind: 'authenticated',
      user: { userId: 'U0002', userRole: 'MANAGER', userName: '佐藤 花子' },
    });

    await startApp(root, api);

    expect(root.querySelector('h1')?.textContent).toBe('S-002 日報カレンダー・一覧');
    expect(root.textContent).toContain('佐藤 花子');
    expect(root.textContent).toContain('上長');
    expect(root.querySelector('form')).toBeNull();
  });

  it('shows S-001 when /me is unauthenticated', async () => {
    const { root, ...api } = deps({ kind: 'unauthenticated' });

    await startApp(root, api);

    expect(root.querySelector('h1')?.textContent).toBe('S-001 ログイン画面');
    expect(root.querySelector<HTMLInputElement>('#login-id')?.value).toBe('');
    expect(root.querySelector('[data-testid="form-error"]')?.hasAttribute('hidden')).toBe(true);
  });

  it('shows S-001 with the safe communication message when /me is unavailable', async () => {
    const { root, ...api } = deps({ kind: 'unavailable' });

    await startApp(root, api);

    expect(root.querySelector('h1')?.textContent).toBe('S-001 ログイン画面');
    expect(root.querySelector('[data-testid="form-error"]')?.textContent).toBe(
      '通信に失敗しました。時間をおいて再度お試しください。',
    );
    expect(root.querySelector('[data-testid="form-error"]')?.hasAttribute('hidden')).toBe(false);
  });

  it('falls back to the safe login screen when the session check rejects', async () => {
    const { root, ...api } = deps();
    api.currentUser.mockRejectedValue(new Error('offline'));

    await startApp(root, api);

    expect(root.querySelector('h1')?.textContent).toBe('S-001 ログイン画面');
    expect(root.querySelector('[data-testid="form-error"]')?.textContent).toBe(
      '通信に失敗しました。時間をおいて再度お試しください。',
    );
  });

  it('moves to S-002 after a successful login', async () => {
    const { root, ...api } = deps(
      { kind: 'unauthenticated' },
      {
        kind: 'success',
        user: { userId: 'U0003', userRole: 'ADMIN', userName: '管理者 一郎' },
      },
    );
    await startApp(root, api);

    root.querySelector<HTMLInputElement>('#login-id')!.value = 'admin001';
    root.querySelector<HTMLInputElement>('#password')!.value = 'secret';
    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('h1')?.textContent).toBe('S-002 日報カレンダー・一覧');
    });
    expect(api.login).toHaveBeenCalledWith('admin001', 'secret');
    expect(root.textContent).toContain('管理者 一郎');
    expect(root.textContent).toContain('管理者');
  });

  it('keeps S-002 and reports when logout rejects', async () => {
    const { root, ...api } = deps({
      kind: 'authenticated',
      user: { userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' },
    });
    api.logout.mockRejectedValue(new Error('offline'));
    await startApp(root, api);

    root.querySelector<HTMLButtonElement>('[data-testid="logout"]')!.click();

    await vi.waitFor(() => {
      expect(root.querySelector('[data-testid="session-error"]')?.textContent).toBe(
        'ログアウトに失敗しました。時間をおいて再度お試しください。',
      );
    });
    expect(root.querySelector('h1')?.textContent).toBe('S-002 日報カレンダー・一覧');
    expect(root.querySelector<HTMLButtonElement>('[data-testid="logout"]')?.disabled).toBe(false);
  });

  it('returns to S-001 after logout and reports a failed logout without hiding S-002', async () => {
    const { root, ...api } = deps({
      kind: 'authenticated',
      user: { userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' },
    });
    await startApp(root, api);

    root.querySelector<HTMLButtonElement>('[data-testid="logout"]')!.click();

    await vi.waitFor(() => {
      expect(root.querySelector('h1')?.textContent).toBe('S-001 ログイン画面');
    });
    expect(api.logout).toHaveBeenCalledOnce();

    api.logout.mockResolvedValue(false);
    api.currentUser.mockResolvedValue({
      kind: 'authenticated',
      user: { userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' },
    });
    await startApp(root, api);
    root.querySelector<HTMLButtonElement>('[data-testid="logout"]')!.click();
    await vi.waitFor(() => {
      expect(root.querySelector('[data-testid="session-error"]')?.textContent).toBe(
        'ログアウトに失敗しました。時間をおいて再度お試しください。',
      );
    });
    expect(root.querySelector('h1')?.textContent).toBe('S-002 日報カレンダー・一覧');
  });
});
