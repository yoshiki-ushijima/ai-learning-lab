import type { AuthenticatedUser } from './features/auth/infrastructure/auth-contract';
import {
  login,
  NETWORK_ERROR_MESSAGE,
  type LoginResult,
} from './features/auth/infrastructure/login-api';
import {
  getCurrentUser,
  logout,
  type CurrentUserResult,
} from './features/auth/infrastructure/session-api';
import { renderLoginPage } from './features/auth/presentation/login-page';
import { renderReportPlaceholder } from './features/reports/presentation/report-placeholder';

export interface AppDependencies {
  currentUser: () => Promise<CurrentUserResult>;
  login: (loginId: string, password: string) => Promise<LoginResult>;
  logout: () => Promise<boolean>;
}

const DEFAULT_DEPENDENCIES: AppDependencies = {
  currentUser: () => getCurrentUser(),
  login: (loginId, password) => login(loginId, password),
  logout: () => logout(),
};

/** 起動時に認証状態を確認し、S-001とS-002プレースホルダを切り替える。 */
export async function startApp(
  root: HTMLElement,
  dependencies: AppDependencies = DEFAULT_DEPENDENCIES,
): Promise<void> {
  const showLogin = (initialMessage?: string): void => {
    renderLoginPage(
      root,
      { login: dependencies.login, onSuccess: (user) => showReports(user) },
      initialMessage === undefined ? {} : { initialMessage },
    );
  };

  const showReports = (user: AuthenticatedUser): void => {
    const placeholder = renderReportPlaceholder(root, user, {
      onLogout: (button) => {
        button.disabled = true;
        void dependencies
          .logout()
          .then((succeeded) => {
            if (succeeded) {
              showLogin();
              root.querySelector<HTMLInputElement>('#login-id')?.focus();
              return;
            }
            button.disabled = false;
            placeholder.showLogoutError(
              'ログアウトに失敗しました。時間をおいて再度お試しください。',
            );
          })
          .catch(() => {
            button.disabled = false;
            placeholder.showLogoutError(
              'ログアウトに失敗しました。時間をおいて再度お試しください。',
            );
          });
      },
    });
  };

  root.innerHTML = '<p class="loading" role="status">読み込み中...</p>';
  let session: CurrentUserResult;
  try {
    session = await dependencies.currentUser();
  } catch {
    session = { kind: 'unavailable' };
  }

  if (session.kind === 'authenticated') {
    showReports(session.user);
    return;
  }
  showLogin(session.kind === 'unavailable' ? NETWORK_ERROR_MESSAGE : undefined);
}
