import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "./api";
import type { MasterData, User } from "./types";

const apiMocks = vi.hoisted(() => ({
  currentUser: vi.fn(),
  loadMasterData: vi.fn(),
  logout: vi.fn(),
  setUnauthorizedHandler: vi.fn(),
}));

const viewMocks = vi.hoisted(() => ({
  renderLogin: vi.fn(),
  renderReports: vi.fn(),
  resetReportListState: vi.fn(),
  renderReportForm: vi.fn(),
  renderReportDetail: vi.fn(),
  renderUserManagement: vi.fn(),
}));

vi.mock("./api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("./api")>();
  return {
    ...actual,
    currentUser: apiMocks.currentUser,
    loadMasterData: apiMocks.loadMasterData,
    logout: apiMocks.logout,
    setUnauthorizedHandler: apiMocks.setUnauthorizedHandler,
  };
});

vi.mock("./views/login", () => ({
  renderLogin: viewMocks.renderLogin,
}));

vi.mock("./views/reports", () => ({
  renderReports: viewMocks.renderReports,
  resetReportListState: viewMocks.resetReportListState,
}));

vi.mock("./views/reportForm", () => ({
  renderReportForm: viewMocks.renderReportForm,
}));

vi.mock("./views/detail", () => ({
  renderReportDetail: viewMocks.renderReportDetail,
}));

vi.mock("./views/users", () => ({
  renderUserManagement: viewMocks.renderUserManagement,
}));

const employee: User = {
  userId: "U001",
  employeeId: "E001",
  userName: "山田 太郎",
  role: "EMPLOYEE",
  groupId: "G001",
  groupName: "第一開発",
  breakTypeId: "B001",
  breakTypeName: "標準休憩",
  workTimeTypeId: "W001",
  workTimeTypeName: "標準勤務",
};

const manager: User = {
  ...employee,
  userId: "UM01",
  employeeId: "M001",
  userName: "鈴木 上長",
  role: "MANAGER",
};

const admin: User = {
  ...employee,
  userId: "UA01",
  employeeId: "A001",
  userName: "管理者 一",
  role: "ADMIN",
};

const masters: MasterData = {
  projects: [],
  workCategories: [],
  holidayTypes: [],
  breakTypes: [],
  workTimeTypes: [],
  employees: [],
  groups: [],
};

type LoginCallbacks = {
  onAuthenticated: (user: User) => void;
};

type AuthenticatedCallbacks = {
  isActive: () => boolean;
  onLogout: () => void;
};

let intervalCallback: TimerHandler | undefined;
let hashChangeHandler: EventListenerOrEventListenerObject | undefined;

function setRoute(hash: string): void {
  history.replaceState(null, "", `#${hash}`);
}

function dispatchRoute(hash: string): void {
  setRoute(hash);
  dispatchHashChange();
}

function dispatchHashChange(): void {
  const event = new HashChangeEvent("hashchange");
  if (typeof hashChangeHandler === "function") {
    hashChangeHandler(event);
  } else {
    hashChangeHandler?.handleEvent(event);
  }
}

async function boot(): Promise<void> {
  await import("./main");
  await vi.waitFor(() => expect(apiMocks.currentUser).toHaveBeenCalledTimes(1));
}

describe("application routing", () => {
  beforeEach(() => {
    vi.resetModules();
    for (const mock of [...Object.values(apiMocks), ...Object.values(viewMocks)]) {
      mock.mockReset();
    }
    apiMocks.currentUser.mockResolvedValue(employee);
    apiMocks.loadMasterData.mockResolvedValue(masters);
    apiMocks.logout.mockResolvedValue(undefined);
    document.body.innerHTML = '<div id="app"></div>';
    intervalCallback = undefined;
    vi.stubGlobal(
      "setInterval",
      vi.fn((callback: TimerHandler) => {
        intervalCallback = callback;
        return 1;
      }),
    );
    const addEventListener = window.addEventListener.bind(window);
    hashChangeHandler = undefined;
    vi.spyOn(window, "addEventListener").mockImplementation(
      ((type: string, listener: EventListenerOrEventListenerObject) => {
        if (type === "hashchange") {
          hashChangeHandler = listener;
          return;
        }
        addEventListener(type, listener);
      }) as typeof window.addEventListener,
    );
    history.replaceState(null, "", "/");
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it("shows login on unauthenticated bootstrap and continues after login", async () => {
    apiMocks.currentUser.mockRejectedValue(
      new ApiError(401, { code: "UNAUTHORIZED", message: "認証が必要です。" }),
    );
    let loginCallbacks: LoginCallbacks | undefined;
    viewMocks.renderLogin.mockImplementation(
      (_root: HTMLElement, _message: string | null, callbacks: LoginCallbacks) => {
        loginCallbacks = callbacks;
      },
    );

    await boot();
    await vi.waitFor(() =>
      expect(viewMocks.renderLogin).toHaveBeenCalledWith(
        document.querySelector("#app"),
        null,
        expect.any(Object),
      ),
    );
    expect(window.location.hash).toBe("#/login");
    expect(apiMocks.loadMasterData).not.toHaveBeenCalled();

    loginCallbacks?.onAuthenticated(employee);
    dispatchHashChange();
    await vi.waitFor(() =>
      expect(viewMocks.renderReports).toHaveBeenCalledWith(
        document.querySelector("#app"),
        employee,
        masters,
        expect.objectContaining({ month: expect.any(String) }),
        expect.objectContaining({
          isActive: expect.any(Function),
          onLogout: expect.any(Function),
        }),
      ),
    );
    expect(window.location.hash).toBe("#/reports");
  });

  it.each([
    ["manager cannot manage users", manager, "/users", viewMocks.renderUserManagement],
    [
      "manager cannot create a report",
      manager,
      "/reports/new?date=2026-12-10",
      viewMocks.renderReportForm,
    ],
    [
      "admin cannot edit an employee report",
      admin,
      "/reports/R001/edit",
      viewMocks.renderReportForm,
    ],
  ])("protects routes: %s", async (_name, user, hash, forbiddenView) => {
    apiMocks.currentUser.mockResolvedValue(user);
    setRoute(hash);

    await boot();

    await vi.waitFor(() => expect(viewMocks.renderReports).toHaveBeenCalled());
    expect(forbiddenView).not.toHaveBeenCalled();
    expect(window.location.hash).toBe("#/reports");
  });

  it("dispatches new, edit, detail, and unknown report routes", async () => {
    setRoute("/reports");
    await boot();
    await vi.waitFor(() => expect(viewMocks.renderReports).toHaveBeenCalled());

    dispatchRoute("/reports/new?date=2026-12-10");
    await vi.waitFor(() =>
      expect(viewMocks.renderReportForm).toHaveBeenCalledWith(
        expect.anything(),
        employee,
        masters,
        null,
        "date=2026-12-10",
        expect.any(Object),
      ),
    );

    dispatchRoute("/reports/R%2F001/edit");
    await vi.waitFor(() =>
      expect(viewMocks.renderReportForm).toHaveBeenLastCalledWith(
        expect.anything(),
        employee,
        masters,
        "R/001",
        "",
        expect.any(Object),
      ),
    );

    dispatchRoute("/reports/R%2F001");
    await vi.waitFor(() =>
      expect(viewMocks.renderReportDetail).toHaveBeenCalledWith(
        expect.anything(),
        employee,
        "R/001",
        expect.any(Object),
      ),
    );

    dispatchRoute("/does-not-exist");
    await vi.waitFor(() =>
      expect(viewMocks.renderReports).toHaveBeenCalledTimes(2),
    );
    expect(window.location.hash).toBe("#/reports");
  });

  it("displays route errors for malformed report identifiers", async () => {
    setRoute("/reports/%E0%A4%A/edit");
    await boot();

    await vi.waitFor(() =>
      expect(document.querySelector("#app")?.textContent).toContain(
        "指定された日報IDが不正です。",
      ),
    );
    expect(viewMocks.renderReportForm).not.toHaveBeenCalled();
    expect(window.location.hash).toContain("/reports/");
  });

  it("allows an admin into user management", async () => {
    apiMocks.currentUser.mockResolvedValue(admin);
    setRoute("/users");
    await boot();

    await vi.waitFor(() =>
      expect(viewMocks.renderUserManagement).toHaveBeenCalledWith(
        document.querySelector("#app"),
        admin,
        masters,
        expect.objectContaining({ isActive: expect.any(Function) }),
      ),
    );
    expect(window.location.hash).toBe("#/users");
  });

  it("recovers from master-data failure through retry", async () => {
    apiMocks.loadMasterData
      .mockRejectedValueOnce(new Error("初期情報を取得できません。"))
      .mockResolvedValueOnce(masters);
    setRoute("/reports");
    await boot();

    await vi.waitFor(() =>
      expect(document.querySelector("#retry-button")).not.toBeNull(),
    );
    expect(document.querySelector("#app")?.textContent).toContain(
      "初期情報を取得できません。",
    );
    document.querySelector<HTMLButtonElement>("#retry-button")?.click();
    await vi.waitFor(() => expect(viewMocks.renderReports).toHaveBeenCalled());
    expect(apiMocks.loadMasterData).toHaveBeenCalledTimes(2);
  });

  it("logs out successfully and routes back to login", async () => {
    let callbacks: AuthenticatedCallbacks | undefined;
    viewMocks.renderReports.mockImplementation(
      (
        root: HTMLElement,
        _user: User,
        _masters: MasterData,
        _criteria: unknown,
        nextCallbacks: AuthenticatedCallbacks,
      ) => {
        callbacks = nextCallbacks;
        root.innerHTML = "";
        return Promise.resolve();
      },
    );
    setRoute("/reports");
    await boot();
    await vi.waitFor(() => expect(callbacks).toBeDefined());

    callbacks?.onLogout();
    await vi.waitFor(() => expect(apiMocks.logout).toHaveBeenCalledTimes(1));
    await vi.waitFor(() => expect(viewMocks.renderLogin).toHaveBeenCalled());
    expect(window.location.hash).toBe("#/login");
    expect(viewMocks.resetReportListState).toHaveBeenCalled();
  });

  it("shows a toast and restores the route when logout fails", async () => {
    let callbacks: AuthenticatedCallbacks | undefined;
    apiMocks.logout.mockRejectedValue(new Error("通信失敗"));
    viewMocks.renderReports.mockImplementation(
      (
        _root: HTMLElement,
        _user: User,
        _masters: MasterData,
        _criteria: unknown,
        nextCallbacks: AuthenticatedCallbacks,
      ) => {
        callbacks = nextCallbacks;
        return Promise.resolve();
      },
    );
    setRoute("/reports");
    await boot();
    await vi.waitFor(() => expect(callbacks).toBeDefined());

    callbacks?.onLogout();
    await vi.waitFor(() =>
      expect(document.querySelector("#app-toast")?.textContent).toContain(
        "ログアウトできませんでした。通信失敗",
      ),
    );
    expect(viewMocks.renderReports).toHaveBeenCalledTimes(2);
  });

  it("forces login and resets state when an authenticated API becomes unauthorized", async () => {
    let unauthorized: ((message?: string) => void) | undefined;
    apiMocks.setUnauthorizedHandler.mockImplementation(
      (handler: (message?: string) => void) => {
        unauthorized = handler;
      },
    );
    setRoute("/reports");
    await boot();
    await vi.waitFor(() => expect(viewMocks.renderReports).toHaveBeenCalled());

    unauthorized?.("セッションは別の端末で終了しました。");

    expect(window.location.hash).toBe("#/login");
    expect(viewMocks.renderLogin).toHaveBeenLastCalledWith(
      document.querySelector("#app"),
      "セッションは別の端末で終了しました。",
      expect.any(Object),
    );
    expect(viewMocks.resetReportListState).toHaveBeenCalled();
  });

  it("refreshes the authenticated user name at the scheduled interval", async () => {
    const renamed = { ...employee, userName: "更新後 名前" };
    apiMocks.currentUser
      .mockResolvedValueOnce(employee)
      .mockResolvedValueOnce(renamed);
    viewMocks.renderReports.mockImplementation((root: HTMLElement) => {
      root.innerHTML =
        '<div class="user-summary"><strong>山田 太郎</strong></div>';
      return Promise.resolve();
    });
    setRoute("/reports");
    await boot();
    await vi.waitFor(() => expect(intervalCallback).toBeDefined());

    if (typeof intervalCallback === "function") {
      intervalCallback();
    }
    await vi.waitFor(() =>
      expect(document.querySelector(".user-summary strong")?.textContent).toBe(
        "更新後 名前",
      ),
    );
    expect(apiMocks.currentUser).toHaveBeenCalledTimes(2);
  });

  it("reroutes when scheduled authentication detects a role change", async () => {
    apiMocks.currentUser
      .mockResolvedValueOnce(employee)
      .mockResolvedValueOnce(manager);
    setRoute("/reports/new");
    await boot();
    await vi.waitFor(() => expect(viewMocks.renderReportForm).toHaveBeenCalled());

    if (typeof intervalCallback === "function") {
      intervalCallback();
    }
    await vi.waitFor(() =>
      expect(apiMocks.loadMasterData).toHaveBeenCalledTimes(2),
    );
    await vi.waitFor(() => expect(viewMocks.renderReports).toHaveBeenCalled());
    expect(window.location.hash).toBe("#/reports");
  });

  it("keeps the current screen and warns when auth refresh fails", async () => {
    apiMocks.currentUser
      .mockResolvedValueOnce(employee)
      .mockRejectedValueOnce(new Error("network unavailable"));
    setRoute("/reports");
    await boot();
    await vi.waitFor(() => expect(viewMocks.renderReports).toHaveBeenCalled());

    if (typeof intervalCallback === "function") {
      intervalCallback();
    }
    await vi.waitFor(() =>
      expect(document.querySelector("#app-toast")?.textContent).toContain(
        "認証状態を更新できませんでした。",
      ),
    );
    expect(window.location.hash).toBe("#/reports");
  });
});
