import { ApiError, login } from "../api";
import { requiredElement } from "../dom";
import type { User } from "../types";

export interface LoginCallbacks {
  onAuthenticated: (user: User) => void;
}

export function renderLogin(
  root: HTMLElement,
  message: string | null,
  callbacks: LoginCallbacks,
): void {
  document.title = "ログイン | 日報管理システム";
  root.innerHTML = `
    <main class="login-page">
      <header class="login-header">
        <div class="brand-mark" aria-hidden="true">日</div>
        <div>
          <p class="eyebrow">日報管理システム</p>
          <h1>ログイン</h1>
          <p class="page-description">社員、上長、管理者の方はこちらからログインしてください。</p>
        </div>
      </header>

      <section class="panel login-panel" aria-labelledby="login-title">
        <h2 class="panel-title" id="login-title">ログイン</h2>
        <form class="login-form" id="login-form" novalidate>
          <p class="notice" id="login-notice">ログインIDとパスワードを入力してください。</p>
          <div class="alert error login-message"${message ? "" : " hidden"} id="login-message" role="alert"></div>

          <div class="field">
            <label for="login-id">ログインID <span class="required">必須</span></label>
            <input id="login-id" name="loginId" type="text" autocomplete="username" aria-describedby="login-id-error" />
            <p class="field-error" id="login-id-error" hidden></p>
          </div>

          <div class="field password-field">
            <label for="password">パスワード <span class="required">必須</span></label>
            <input id="password" name="password" type="password" autocomplete="current-password" aria-describedby="password-error" />
            <p class="field-error" id="password-error" hidden></p>
            <button class="button secondary visibility-button" id="toggle-password" type="button" aria-controls="password" aria-pressed="false">表示</button>
          </div>

          <button class="button primary full-width" id="login-button" type="submit">ログイン</button>
        </form>
      </section>

      <footer class="login-footer">日報管理システム</footer>
    </main>
  `;

  const form = requiredElement<HTMLFormElement>(root, "#login-form");
  const loginId = requiredElement<HTMLInputElement>(root, "#login-id");
  const password = requiredElement<HTMLInputElement>(root, "#password");
  const toggle = requiredElement<HTMLButtonElement>(root, "#toggle-password");
  const submit = requiredElement<HTMLButtonElement>(root, "#login-button");
  const alert = requiredElement<HTMLElement>(root, "#login-message");
  const notice = requiredElement<HTMLElement>(root, "#login-notice");

  if (message) {
    alert.textContent = message;
    alert.hidden = false;
  }

  const clearFieldError = (field: HTMLInputElement, errorId: string) => {
    field.removeAttribute("aria-invalid");
    const error = requiredElement<HTMLElement>(root, errorId);
    error.hidden = true;
    error.textContent = "";
  };

  const clearAuthenticationMessage = () => {
    alert.hidden = true;
    alert.textContent = "";
  };

  loginId.addEventListener("input", () => {
    clearFieldError(loginId, "#login-id-error");
    clearAuthenticationMessage();
  });
  password.addEventListener("input", () => {
    clearFieldError(password, "#password-error");
    clearAuthenticationMessage();
  });

  toggle.addEventListener("click", () => {
    const visible = password.type === "text";
    password.type = visible ? "password" : "text";
    toggle.textContent = visible ? "表示" : "非表示";
    toggle.setAttribute("aria-pressed", String(!visible));
    toggle.setAttribute(
      "aria-label",
      visible ? "パスワードを表示" : "パスワードを隠す",
    );
  });

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    alert.hidden = true;
    alert.textContent = "";
    clearFieldError(loginId, "#login-id-error");
    clearFieldError(password, "#password-error");
    submit.disabled = true;
    submit.textContent = "ログイン中...";
    notice.textContent = "認証しています。";

    try {
      const user = await login(loginId.value, password.value);
      password.value = "";
      callbacks.onAuthenticated(user);
    } catch (error) {
      password.value = "";
      password.type = "password";
      toggle.textContent = "表示";
      toggle.setAttribute("aria-pressed", "false");
      submit.disabled = false;
      submit.textContent = "ログイン";
      notice.textContent = "ログインIDとパスワードを入力してください。";

      if (error instanceof ApiError) {
        alert.textContent = error.message;
        alert.hidden = false;
        for (const [field, errorMessage] of Object.entries(error.fieldErrors)) {
          const input = field === "loginId" ? loginId : field === "password" ? password : null;
          const errorId = field === "loginId" ? "#login-id-error" : field === "password" ? "#password-error" : null;
          if (input && errorId) {
            input.setAttribute("aria-invalid", "true");
            const fieldMessage = requiredElement<HTMLElement>(root, errorId);
            fieldMessage.textContent = errorMessage;
            fieldMessage.hidden = false;
          }
        }
        if (error.fieldErrors.loginId) loginId.focus();
        else password.focus();
      } else {
        alert.textContent = "ログイン処理を完了できませんでした。通信状態を確認して再度お試しください。";
        alert.hidden = false;
        password.focus();
      }
    }
  });
}
