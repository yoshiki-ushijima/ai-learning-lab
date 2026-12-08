import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderLoginPage } from '../src/features/auth/presentation/login-page';
import type { LoginResult } from '../src/features/auth/infrastructure/login-api';

function setup(
  result: LoginResult | Promise<LoginResult> = {
    kind: 'form',
    message: 'ログインIDまたはパスワードが正しくありません。',
  },
) {
  document.body.innerHTML = '<div id="app"></div>';
  const root = document.querySelector<HTMLElement>('#app')!;
  const login = vi.fn().mockImplementation(() => Promise.resolve(result));
  const onSuccess = vi.fn();
  renderLoginPage(root, { login, onSuccess });
  return { root, login, onSuccess };
}

function submit(root: HTMLElement): void {
  const form = root.querySelector('form')!;
  form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
}

afterEach(() => {
  document.body.innerHTML = '';
  vi.restoreAllMocks();
});

describe('S-001 login page', () => {
  it('renders the agreed labels, empty fields, initial guidance, and no native required validation', () => {
    const { root } = setup();

    expect(root.querySelector('h1')?.textContent).toBe('S-001 ログイン画面');
    expect(root.querySelector('.screen-note')?.textContent).toBe(
      '社員、上長、管理者がログインする。',
    );
    expect(root.querySelector('label[for="login-id"]')?.textContent).toBe('ログインID（必須）');
    expect(root.querySelector('label[for="password"]')?.textContent).toBe('パスワード（必須）');
    expect(root.querySelector<HTMLInputElement>('#login-id')?.value).toBe('');
    expect(root.querySelector<HTMLInputElement>('#password')?.value).toBe('');
    expect(root.querySelector<HTMLInputElement>('#login-id')?.required).toBe(false);
    expect(root.querySelector<HTMLInputElement>('#password')?.required).toBe(false);
    expect(root.querySelector('[data-testid="info"]')?.textContent).toBe('ログインしてください。');
    expect(root.querySelector('[data-testid="form-error"]')?.hasAttribute('hidden')).toBe(true);
    expect(root.querySelector<HTMLButtonElement>('#password-toggle')?.textContent).toBe('表示');
    expect(
      root.querySelector<HTMLButtonElement>('#password-toggle')?.getAttribute('aria-pressed'),
    ).toBe('false');
  });

  it('submits empty values without client-side validation and disables the controls while sending', async () => {
    let resolve!: (value: LoginResult) => void;
    const pending = new Promise<LoginResult>((done) => {
      resolve = done;
    });
    const { root, login } = setup(pending);

    submit(root);

    expect(login).toHaveBeenCalledWith('', '');
    expect(root.querySelector<HTMLInputElement>('#login-id')?.disabled).toBe(true);
    expect(root.querySelector<HTMLInputElement>('#password')?.disabled).toBe(true);
    expect(root.querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(true);
    expect(root.querySelector<HTMLButtonElement>('button[type="submit"]')?.textContent).toBe(
      'ログイン中...',
    );

    resolve({ kind: 'form', message: 'ログインIDを入力してください。' });
    await vi.waitFor(() => {
      expect(root.querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(false);
    });
  });

  it('does not send twice while the first request is pending', () => {
    const { root, login } = setup(new Promise<LoginResult>(() => {}));

    submit(root);
    submit(root);

    expect(login).toHaveBeenCalledOnce();
  });

  it('calls onSuccess with the contract user and hides the form', async () => {
    const { root, onSuccess } = setup({
      kind: 'success',
      user: { userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' },
    });

    submit(root);

    await vi.waitFor(() => {
      expect(onSuccess).toHaveBeenCalledWith({
        userId: 'U0001',
        userRole: 'EMPLOYEE',
        userName: '山田 太郎',
      });
    });
  });

  it('shows a display error instead of a network error when the success handler fails', async () => {
    document.body.innerHTML = '<div id="app"></div>';
    const root = document.querySelector<HTMLElement>('#app')!;
    const login = vi.fn().mockResolvedValue({
      kind: 'success',
      user: { userId: 'U0001', userRole: 'EMPLOYEE', userName: '山田 太郎' },
    });
    const onSuccess = vi.fn(() => {
      throw new Error('render failed');
    });
    renderLoginPage(root, { login, onSuccess });

    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('[data-testid="form-error"]')?.textContent).toBe(
        '画面の表示に失敗しました。再読み込みしてください。',
      );
    });
  });

  it('shows a field error under the field, clears the password, and focuses the invalid field', async () => {
    const { root } = setup({
      kind: 'field',
      field: 'loginId',
      message: 'ログインIDが不正です',
    });
    const loginId = root.querySelector<HTMLInputElement>('#login-id')!;
    const password = root.querySelector<HTMLInputElement>('#password')!;
    loginId.value = 'user@01';
    password.value = 'secret';

    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('#login-id-error')?.textContent).toBe('ログインIDが不正です');
    });
    expect(root.querySelector('#login-id-error')?.hasAttribute('hidden')).toBe(false);
    expect(loginId.value).toBe('user@01');
    expect(password.value).toBe('');
    expect(loginId.getAttribute('aria-invalid')).toBe('true');
    expect(loginId.getAttribute('aria-describedby')).toBe('login-id-error');
    expect(root.querySelector('[data-testid="info"]')?.hasAttribute('hidden')).toBe(true);
    expect(document.activeElement).toBe(loginId);
  });

  it('clears the field error when the user edits that field', async () => {
    const { root } = setup({
      kind: 'field',
      field: 'password',
      message: 'パスワードを入力してください。',
    });
    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('#password-error')?.hasAttribute('hidden')).toBe(false);
    });

    const password = root.querySelector<HTMLInputElement>('#password')!;
    password.value = 'x';
    password.dispatchEvent(new Event('input', { bubbles: true }));

    expect(root.querySelector('#password-error')?.hasAttribute('hidden')).toBe(true);
    expect(password.hasAttribute('aria-invalid')).toBe(false);
    expect(password.hasAttribute('aria-describedby')).toBe(false);
    expect(root.querySelector('[data-testid="info"]')?.hasAttribute('hidden')).toBe(false);
  });

  it('shows a form error at the top, clears the password, focuses the ID, and keeps password visibility', async () => {
    const { root } = setup({
      kind: 'form',
      message: 'ログインIDまたはパスワードが正しくありません。',
    });
    const loginId = root.querySelector<HTMLInputElement>('#login-id')!;
    const password = root.querySelector<HTMLInputElement>('#password')!;
    const toggle = root.querySelector<HTMLButtonElement>('#password-toggle')!;
    loginId.value = 'employee001';
    password.value = 'wrong';
    toggle.click();

    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('[data-testid="form-error"]')?.textContent).toBe(
        'ログインIDまたはパスワードが正しくありません。',
      );
    });
    expect(root.querySelector('[data-testid="form-error"]')?.getAttribute('role')).toBe('alert');
    expect(root.querySelector('[data-testid="form-error"]')?.hasAttribute('hidden')).toBe(false);
    expect(root.querySelector('[data-testid="info"]')?.hasAttribute('hidden')).toBe(true);
    expect(loginId.value).toBe('employee001');
    expect(password.value).toBe('');
    expect(password.type).toBe('text');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');
    expect(toggle.textContent).toBe('非表示');
    expect(document.activeElement).toBe(loginId);
  });

  it('toggles password visibility and synchronizes the accessible name', () => {
    const { root } = setup();
    const password = root.querySelector<HTMLInputElement>('#password')!;
    const toggle = root.querySelector<HTMLButtonElement>('#password-toggle')!;

    toggle.click();
    expect(password.type).toBe('text');
    expect(toggle.textContent).toBe('非表示');
    expect(toggle.getAttribute('aria-label')).toBe('パスワードを非表示');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');

    toggle.click();
    expect(password.type).toBe('password');
    expect(toggle.textContent).toBe('表示');
    expect(toggle.getAttribute('aria-label')).toBe('パスワードを表示');
    expect(toggle.getAttribute('aria-pressed')).toBe('false');
  });

  it('shows the safe form error when the API promise rejects', async () => {
    document.body.innerHTML = '<div id="app"></div>';
    const root = document.querySelector<HTMLElement>('#app')!;
    const login = vi.fn().mockRejectedValue(new Error('boom'));
    renderLoginPage(root, { login, onSuccess: vi.fn() });
    root.querySelector<HTMLInputElement>('#login-id')!.value = 'employee001';

    submit(root);

    await vi.waitFor(() => {
      expect(root.querySelector('[data-testid="form-error"]')?.textContent).toBe(
        '通信に失敗しました。時間をおいて再度お試しください。',
      );
    });
    expect(root.querySelector<HTMLInputElement>('#password')?.value).toBe('');
    expect(document.activeElement).toBe(root.querySelector('#login-id'));
  });

  it('clears a form error when either input is edited', async () => {
    const { root } = setup({
      kind: 'form',
      message: '通信に失敗しました。時間をおいて再度お試しください。',
    });
    submit(root);
    await vi.waitFor(() => {
      expect(root.querySelector('[data-testid="form-error"]')?.hasAttribute('hidden')).toBe(false);
    });

    const loginId = root.querySelector<HTMLInputElement>('#login-id')!;
    loginId.value = 'employee001';
    loginId.dispatchEvent(new Event('input', { bubbles: true }));

    expect(root.querySelector('[data-testid="form-error"]')?.hasAttribute('hidden')).toBe(true);
    expect(root.querySelector('[data-testid="info"]')?.hasAttribute('hidden')).toBe(false);
  });
});
