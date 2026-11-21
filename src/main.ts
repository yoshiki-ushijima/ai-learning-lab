import { ApiError, currentUser, loadMasterData, logout, setUnauthorizedHandler } from "./api";
import { requiredElement } from "./dom";
import { currentMonth } from "./format";
import type { MasterData, ReportSearchCriteria, User } from "./types";
import { renderReportDetail } from "./views/detail";
import { renderLogin } from "./views/login";
import { renderReportForm } from "./views/reportForm";
import { renderReports, resetReportListState } from "./views/reports";
import { appShell, errorPanel } from "./views/shell";
import { renderUserManagement } from "./views/users";
import "./styles.css";

const root = requiredElement<HTMLElement>(document, "#app");
let user: User | null = null;
let masters: MasterData | null = null;
let authMessage: string | null = null;
let routeVersion = 0;
let refreshInProgress = false;
let bootstrapping = true;
let authRefreshErrorShown = false;

const searchCriteria: ReportSearchCriteria = {
  month: currentMonth(),
  from: "",
  to: "",
  employeeId: "",
  groupId: "",
  approvalStatus: "",
  holidayType: "",
};

function resetAuthenticatedViewState(): void {
  Object.assign(searchCriteria, {
    month: currentMonth(),
    from: "",
    to: "",
    employeeId: "",
    groupId: "",
    approvalStatus: "",
    holidayType: "",
  });
  resetReportListState();
}

function showLogin(message: string | null = authMessage): void {
  renderLogin(root, message, {
    onAuthenticated: (authenticatedUser) => {
      user = authenticatedUser;
      masters = null;
      authMessage = null;
      resetAuthenticatedViewState();
      routeVersion += 1;
      window.location.hash = "/reports";
    },
  });
}

function showToast(message: string): void {
  const existing = document.querySelector("#app-toast");
  existing?.remove();
  const toast = document.createElement("div");
  toast.id = "app-toast";
  toast.className = "toast";
  toast.setAttribute("role", "alert");
  toast.textContent = message;
  document.body.append(toast);
  window.setTimeout(() => toast.remove(), 6000);
}

async function doLogout(): Promise<void> {
  routeVersion += 1;
  try {
    await logout();
    user = null;
    masters = null;
    resetAuthenticatedViewState();
    routeVersion += 1;
    authMessage = null;
    window.location.hash = "/login";
    showLogin();
  } catch (error) {
    showToast(
      error instanceof Error
        ? `ログアウトできませんでした。${error.message}`
        : "ログアウトできませんでした。通信状態を確認してください。",
    );
    await route();
  }
}

function authenticatedCallbacks(
  version: number,
  activeUser: User,
) {
  return {
    isActive: () =>
      version === routeVersion &&
      user?.userId === activeUser.userId &&
      user?.role === activeUser.role,
    onLogout: () => {
      void doLogout();
    },
  };
}

setUnauthorizedHandler((message) => {
  if (bootstrapping) {
    return;
  }
  user = null;
  masters = null;
  resetAuthenticatedViewState();
  routeVersion += 1;
  authMessage =
    message && message !== "認証が必要です。"
      ? message
      : "セッションの有効期限が切れました。再度ログインしてください。";
  if (window.location.hash !== "#/login") {
    history.replaceState(null, "", "#/login");
  }
  showLogin(authMessage);
});

async function ensureMasters(): Promise<MasterData | null> {
  if (masters) return masters;
  masters = await loadMasterData();
  return masters;
}

function decodeReportId(segment: string): string {
  try {
    return decodeURIComponent(segment);
  } catch {
    throw new Error("指定された日報IDが不正です。");
  }
}

async function route(): Promise<void> {
  const version = ++routeVersion;
  const hash = window.location.hash.replace(/^#/, "") || "/reports";

  if (!user || hash === "/login") {
    if (hash !== "/login" && user === null && !authMessage) {
      history.replaceState(null, "", "#/login");
    }
    showLogin();
    return;
  }

  let routeMasters: MasterData;
  try {
    const loaded = await ensureMasters();
    if (!loaded || version !== routeVersion) return;
    routeMasters = loaded;
  } catch (error) {
    if (version !== routeVersion || !user) return;
    root.innerHTML = appShell({
      user,
      title: "日報管理システム",
      description: "情報を再取得しています。",
      content: errorPanel(
        error instanceof Error ? error.message : "初期情報を取得できませんでした。",
      ),
    });
    requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
      "click",
      () => void doLogout(),
    );
    root.querySelector("#retry-button")?.addEventListener("click", () => {
      masters = null;
      void route();
    });
    return;
  }

  if (hash === "/reports" || hash === "/") {
    await renderReports(
      root,
      user,
      routeMasters,
      searchCriteria,
      authenticatedCallbacks(version, user),
    );
    return;
  }

  if (hash === "/users") {
    if (user.role !== "ADMIN") {
      history.replaceState(null, "", "#/reports");
      await route();
      return;
    }
    await renderUserManagement(
      root,
      user,
      routeMasters,
      authenticatedCallbacks(version, user),
    );
    return;
  }

  if (hash.startsWith("/reports/new")) {
    if (user.role !== "EMPLOYEE") {
      history.replaceState(null, "", "#/reports");
      await route();
      return;
    }
    const [, query = ""] = hash.split("?");
    await renderReportForm(
      root,
      user,
      routeMasters,
      null,
      query,
      {
        ...authenticatedCallbacks(version, user),
        onSaved: () => {
          window.location.hash = "/reports";
        },
        onRetry: () => void route(),
      },
    );
    return;
  }

  const editMatch = /^\/reports\/([^/]+)\/edit$/.exec(hash);
  if (editMatch?.[1]) {
    if (user.role !== "EMPLOYEE") {
      history.replaceState(null, "", "#/reports");
      await route();
      return;
    }
    try {
      await renderReportForm(
        root,
        user,
        routeMasters,
        decodeReportId(editMatch[1]),
        "",
        {
          ...authenticatedCallbacks(version, user),
          onSaved: () => {
            window.location.hash = "/reports";
          },
          onRetry: () => void route(),
        },
      );
    } catch (error) {
      root.innerHTML = appShell({
        user,
        title: "日報編集",
        content: errorPanel(
          error instanceof Error ? error.message : "日報IDが不正です。",
          false,
        ),
      });
      requiredElement<HTMLButtonElement>(
        root,
        "#logout-button",
      ).addEventListener("click", () => void doLogout());
    }
    return;
  }

  const detailMatch = /^\/reports\/([^/]+)$/.exec(hash);
  if (detailMatch?.[1]) {
    try {
      await renderReportDetail(
        root,
        user,
        decodeReportId(detailMatch[1]),
        {
          ...authenticatedCallbacks(version, user),
          onRetry: () => void route(),
        },
      );
    } catch (error) {
      root.innerHTML = appShell({
        user,
        title: "日報詳細",
        content: errorPanel(
          error instanceof Error ? error.message : "日報IDが不正です。",
          false,
        ),
      });
      requiredElement<HTMLButtonElement>(
        root,
        "#logout-button",
      ).addEventListener("click", () => void doLogout());
    }
    return;
  }

  history.replaceState(null, "", "#/reports");
  await route();
}

async function refreshAuthentication(): Promise<void> {
  if (!user || refreshInProgress || document.visibilityState !== "visible") return;
  refreshInProgress = true;
  const previousUser = user;
  try {
    const latest = await currentUser();
    if (
      latest.userId !== previousUser.userId ||
      latest.role !== previousUser.role
    ) {
      user = latest;
      masters = null;
      resetAuthenticatedViewState();
      history.replaceState(null, "", "#/reports");
      await route();
    } else {
      user = latest;
      const name = document.querySelector<HTMLElement>(".user-summary strong");
      if (name) name.textContent = latest.userName;
    }
    authRefreshErrorShown = false;
  } catch (error) {
    if (
      !authRefreshErrorShown &&
      !(error instanceof ApiError && error.status === 401)
    ) {
      showToast("認証状態を更新できませんでした。現在の画面の入力は保持しています。");
      authRefreshErrorShown = true;
    }
  } finally {
    refreshInProgress = false;
  }
}

window.addEventListener("hashchange", () => void route());
window.setInterval(() => void refreshAuthentication(), 60_000);

async function bootstrap(): Promise<void> {
  try {
    user = await currentUser();
    if (window.location.hash === "" || window.location.hash === "#/login") {
      history.replaceState(null, "", "#/reports");
    }
  } catch (error) {
    user = null;
    if (!(error instanceof ApiError && error.status === 401)) {
      authMessage =
        "サーバーへ接続できません。バックエンドを起動してから再度お試しください。";
    }
  }
  bootstrapping = false;
  await route();
}

void bootstrap();
