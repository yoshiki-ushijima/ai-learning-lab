import { escapeHtml } from "../dom";
import { roleLabel } from "../format";
import type { User } from "../types";

export interface ShellOptions {
  user: User;
  title: string;
  description?: string;
  actions?: string;
  content: string;
  active?: "reports" | "users";
  screenId?: string;
}

export function appShell({
  user,
  title,
  description = "",
  actions = "",
  content,
  active = "reports",
  screenId,
}: ShellOptions): string {
  const resolvedScreenId = screenId ?? (
    title.startsWith("日報詳細")
      ? "S-005"
      : title.startsWith("日報登録")
        ? "S-003"
        : title.startsWith("日報編集")
          ? "S-004"
          : "S-002"
  );
  return `
    <div class="app-shell">
      <header class="topbar">
        <a class="brand" href="#/reports" aria-label="日報カレンダー・一覧へ戻る">
          <span class="brand-mark" aria-hidden="true">日</span>
          <span>日報管理システム</span>
        </a>
        <div class="user-menu">
          <div class="user-summary">
            <strong>${escapeHtml(user.userName)}</strong>
            <span>${escapeHtml(roleLabel(user.role))}</span>
          </div>
          <button class="button secondary compact" id="logout-button" type="button">ログアウト</button>
        </div>
      </header>
      <div class="workspace">
        <aside class="sidebar" aria-label="メインナビゲーション">
          <nav>
            <a href="#/reports"${active === "reports" ? ' aria-current="page"' : ""}>
              <span aria-hidden="true">▦</span>
              日報カレンダー・一覧
            </a>
            ${user.role === "ADMIN" ? `
              <a href="#/users"${active === "users" ? ' aria-current="page"' : ""}>
                <span aria-hidden="true">♙</span>
                利用者管理
              </a>
            ` : ""}
          </nav>
        </aside>
        <main class="main-content">
          <div class="screen-header">
            <div>
              <p class="screen-id">${resolvedScreenId}</p>
              <h1 tabindex="-1" id="page-title">${escapeHtml(title)}</h1>
              ${description ? `<p class="screen-description">${escapeHtml(description)}</p>` : ""}
            </div>
            <div class="screen-actions">${actions}</div>
          </div>
          ${content}
        </main>
      </div>
    </div>
  `;
}

export function loadingShell(
  user: User,
  title: string,
  active: "reports" | "users" = "reports",
  screenId?: string,
): string {
  return appShell({
    user,
    title,
    description: "情報を取得しています。",
    content: `
      <section class="loading-panel" role="status" aria-live="polite">
        <span class="spinner" aria-hidden="true"></span>
        <span>読み込み中...</span>
      </section>
    `,
    active,
    ...(screenId ? { screenId } : {}),
  });
}

export function errorPanel(
  message: string,
  retryAction = true,
): string {
  return `
    <section class="alert error" role="alert">
      <div>${escapeHtml(message)}</div>
      ${retryAction ? '<button class="button secondary" id="retry-button" type="button">再取得</button>' : ""}
    </section>
  `;
}
