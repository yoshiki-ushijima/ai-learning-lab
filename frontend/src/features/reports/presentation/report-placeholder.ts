import type { AuthenticatedUser, UserRole } from '../../auth/infrastructure/auth-contract';

export interface ReportPlaceholderDependencies {
  onLogout: (button: HTMLButtonElement) => void;
}

export interface ReportPlaceholderController {
  showLogoutError: (message: string) => void;
}

const ROLE_LABELS: Record<UserRole, string> = {
  EMPLOYEE: '社員',
  MANAGER: '上長',
  ADMIN: '管理者',
};

export function roleLabel(role: UserRole): string {
  return ROLE_LABELS[role];
}

/** S-002未実装の間、認証済み利用者とログアウトだけを提供するプレースホルダ。 */
export function renderReportPlaceholder(
  root: HTMLElement,
  user: AuthenticatedUser,
  dependencies: ReportPlaceholderDependencies,
): ReportPlaceholderController {
  root.innerHTML = `
    <section class="screen" id="reports" aria-labelledby="reports-title">
      <div class="screen-header">
        <div>
          <h1 class="screen-title" id="reports-title">S-002 日報カレンダー・一覧</h1>
          <p class="screen-note">準備中です。</p>
        </div>
        <button class="btn" type="button" data-testid="logout">ログアウト</button>
      </div>
      <div class="panel">
        <h2 class="panel-title">ログイン中の利用者</h2>
        <div class="panel-body">
          <dl class="user-summary">
            <div><dt>利用者</dt><dd data-testid="current-user-name"></dd></div>
            <div><dt>ロール</dt><dd data-testid="current-user-role"></dd></div>
          </dl>
          <p class="muted">日報カレンダー・一覧は今後実装します。</p>
          <p class="alert error" data-testid="session-error" role="alert" hidden></p>
        </div>
      </div>
    </section>
  `;

  const name = root.querySelector<HTMLElement>('[data-testid="current-user-name"]');
  const role = root.querySelector<HTMLElement>('[data-testid="current-user-role"]');
  const logout = root.querySelector<HTMLButtonElement>('[data-testid="logout"]');
  const error = root.querySelector<HTMLElement>('[data-testid="session-error"]');
  if (name === null || role === null || logout === null || error === null) {
    throw new Error('incomplete S-002 placeholder markup');
  }

  name.textContent = user.userName;
  role.textContent = roleLabel(user.userRole);
  logout.addEventListener('click', () => dependencies.onLogout(logout));

  return {
    showLogoutError: (message: string): void => {
      error.textContent = message;
      error.hidden = false;
    },
  };
}
