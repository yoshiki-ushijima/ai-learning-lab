import type { AuthenticatedUser } from '../infrastructure/auth-contract';
import type { LoginResult } from '../infrastructure/login-api';

export interface LoginPageDependencies {
  login: (loginId: string, password: string) => Promise<LoginResult>;
  onSuccess: (user: AuthenticatedUser) => void;
}

export interface LoginPageOptions {
  initialMessage?: string;
}

function byId<T extends HTMLElement>(root: ParentNode, id: string): T {
  const element = root.querySelector<T>(`#${id}`);
  if (element === null) throw new Error(`missing element: ${id}`);
  return element;
}

function fieldErrorId(field: 'loginId' | 'password'): string {
  return field === 'loginId' ? 'login-id-error' : 'password-error';
}

/** S-001を描画し、送信中・項目エラー・フォームエラー・パスワード表示を管理する。 */
export function renderLoginPage(
  root: HTMLElement,
  dependencies: LoginPageDependencies,
  options: LoginPageOptions = {},
): void {
  root.innerHTML = `
    <section class="screen" id="login" aria-labelledby="login-title">
      <div class="screen-header">
        <div>
          <h1 class="screen-title" id="login-title">S-001 ログイン画面</h1>
          <p class="screen-note">社員、上長、管理者がログインする。</p>
        </div>
      </div>
      <div class="login-wrap">
        <div class="panel login-panel">
          <h2 class="panel-title">ログイン</h2>
          <div class="panel-body">
            <form id="login-form" novalidate>
              <div class="alert error" data-testid="form-error" role="alert" hidden></div>
              <div class="alert" data-testid="info">ログインしてください。</div>
              <div class="field">
                <label for="login-id">ログインID（必須）</label>
                <input id="login-id" name="loginId" type="text" autocomplete="username" aria-required="true">
                <p class="alert error field-error" id="login-id-error" hidden></p>
              </div>
              <div class="field field-spaced">
                <label for="password">パスワード（必須）</label>
                <input id="password" name="password" type="password" autocomplete="current-password" aria-required="true">
                <button id="password-toggle" class="btn" type="button" aria-label="パスワードを表示" aria-pressed="false">表示</button>
                <p class="alert error field-error" id="password-error" hidden></p>
              </div>
              <div class="toolbar login-actions">
                <button class="btn primary" type="submit">ログイン</button>
              </div>
            </form>
          </div>
        </div>
      </div>
    </section>
  `;

  const form = byId<HTMLFormElement>(root, 'login-form');
  const loginId = byId<HTMLInputElement>(root, 'login-id');
  const password = byId<HTMLInputElement>(root, 'password');
  const toggle = byId<HTMLButtonElement>(root, 'password-toggle');
  const submit = root.querySelector<HTMLButtonElement>('button[type="submit"]');
  const formError = root.querySelector<HTMLElement>('[data-testid="form-error"]');
  const info = root.querySelector<HTMLElement>('[data-testid="info"]');
  if (submit === null || formError === null || info === null)
    throw new Error('incomplete S-001 markup');

  let sending = false;

  const clearFieldError = (field: 'loginId' | 'password'): void => {
    const input = field === 'loginId' ? loginId : password;
    const error = byId<HTMLElement>(root, fieldErrorId(field));
    error.hidden = true;
    error.textContent = '';
    input.removeAttribute('aria-invalid');
    input.removeAttribute('aria-describedby');
    const other = byId<HTMLElement>(
      root,
      fieldErrorId(field === 'loginId' ? 'password' : 'loginId'),
    );
    if (formError.hidden && other.hidden) info.hidden = false;
  };

  const showFieldError = (field: 'loginId' | 'password', message: string): void => {
    const input = field === 'loginId' ? loginId : password;
    const id = fieldErrorId(field);
    const error = byId<HTMLElement>(root, id);
    error.textContent = message;
    error.hidden = false;
    info.hidden = true;
    input.setAttribute('aria-invalid', 'true');
    input.setAttribute('aria-describedby', id);
  };

  const clearFormError = (): void => {
    formError.textContent = '';
    formError.hidden = true;
    info.hidden = false;
  };

  const showFormError = (message: string): void => {
    formError.textContent = message;
    formError.hidden = false;
    info.hidden = true;
  };

  const setSending = (value: boolean): void => {
    loginId.disabled = value;
    password.disabled = value;
    submit.disabled = value;
    submit.textContent = value ? 'ログイン中...' : 'ログイン';
  };

  const onInput = (field: 'loginId' | 'password'): void => {
    clearFieldError(field);
    if (!formError.hidden) clearFormError();
  };

  loginId.addEventListener('input', () => onInput('loginId'));
  password.addEventListener('input', () => onInput('password'));
  toggle.addEventListener('click', () => {
    const shown = password.type === 'text';
    password.type = shown ? 'password' : 'text';
    toggle.textContent = shown ? '表示' : '非表示';
    toggle.setAttribute('aria-label', shown ? 'パスワードを表示' : 'パスワードを非表示');
    toggle.setAttribute('aria-pressed', shown ? 'false' : 'true');
  });

  form.addEventListener('submit', (event) => {
    event.preventDefault();
    if (sending) return;
    sending = true;
    clearFormError();
    clearFieldError('loginId');
    clearFieldError('password');
    setSending(true);

    void dependencies.login(loginId.value, password.value).then(
      (result) => {
        setSending(false);
        sending = false;
        if (result.kind === 'success') {
          try {
            dependencies.onSuccess(result.user);
          } catch {
            showFormError('画面の表示に失敗しました。再読み込みしてください。');
          }
          return;
        }

        password.value = '';
        if (result.kind === 'field') {
          showFieldError(result.field, result.message);
          (result.field === 'loginId' ? loginId : password).focus();
          return;
        }
        showFormError(result.message);
        loginId.focus();
      },
      () => {
        setSending(false);
        sending = false;
        password.value = '';
        showFormError('通信に失敗しました。時間をおいて再度お試しください。');
        loginId.focus();
      },
    );
  });

  if (options.initialMessage !== undefined) showFormError(options.initialMessage);
}
