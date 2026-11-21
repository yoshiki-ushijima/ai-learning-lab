import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type {
  CreateManagedUserInput,
  ReportInput,
  ReportSearchCriteria,
  User,
} from "./types";

const user: User = {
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

const report = {
  reportId: "R001",
  employeeUserId: "U001",
  employeeId: "E001",
  employeeName: "山田 太郎",
  groupId: "G001",
  groupName: "第一開発",
  reportDate: "2026-12-20",
  holidayType: "WORKDAY",
  holidayTypeName: "出勤",
  workMinutes: 480,
  totalWorkItemMinutes: 480,
  approvalStatus: "DRAFT",
  submittedAt: null,
  approverName: null,
  approvedAt: null,
  breakTypeId: "B001",
  breakTypeName: "標準休憩",
  workTimeTypeId: "W001",
  workTimeTypeName: "標準勤務",
  startTime: "09:00",
  endTime: "18:00",
  breakMinutes: 60,
  regularWorkMinutes: 480,
  overtimeWorkMinutes: 0,
  nightWorkMinutes: 0,
  remarks: null,
  rejectorName: null,
  rejectedAt: null,
  rejectComment: null,
  workItems: [],
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function fetchMock(...responses: Response[]): ReturnType<typeof vi.fn> {
  const mock = vi.fn();
  for (const response of responses) {
    mock.mockResolvedValueOnce(response);
  }
  vi.stubGlobal("fetch", mock);
  return mock;
}

describe("frontend API client", () => {
  beforeEach(() => {
    vi.resetModules();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("fetches and attaches a CSRF token for login and logout", async () => {
    const api = await import("./api");
    const mock = fetchMock(
      jsonResponse({
        token: "csrf-login",
        headerName: "X-CSRF-TEST",
        parameterName: "_csrf",
      }),
      jsonResponse(user),
      jsonResponse({
        token: "csrf-logout",
        headerName: "",
        parameterName: "_csrf",
      }),
      new Response(null, { status: 204 }),
    );

    await expect(api.login("employee.one", "secret")).resolves.toMatchObject(user);
    await expect(api.logout()).resolves.toBeUndefined();

    expect(mock).toHaveBeenCalledTimes(4);
    const loginInit = mock.mock.calls[1]?.[1] as RequestInit;
    expect(loginInit.method).toBe("POST");
    expect(loginInit.body).toBe(
      JSON.stringify({ loginId: "employee.one", password: "secret" }),
    );
    expect(new Headers(loginInit.headers).get("X-CSRF-TEST")).toBe("csrf-login");
    const logoutInit = mock.mock.calls[3]?.[1] as RequestInit;
    expect(logoutInit.method).toBe("POST");
    expect(new Headers(logoutInit.headers).get("X-CSRF-TOKEN")).toBe(
      "csrf-logout",
    );
    expect(new Headers(logoutInit.headers).get("Accept")).toBe("application/json");
    expect(logoutInit.credentials).toBe("same-origin");
    expect(logoutInit.cache).toBe("no-store");
  });

  it("refreshes an invalidated CSRF token after a forbidden mutation", async () => {
    const api = await import("./api");
    const mock = fetchMock(
      jsonResponse({
        token: "expired",
        headerName: "X-CSRF-TOKEN",
        parameterName: "_csrf",
      }),
      jsonResponse(
        { code: "FORBIDDEN", message: "トークンが期限切れです。" },
        403,
      ),
      jsonResponse({
        token: "fresh",
        headerName: "X-CSRF-TOKEN",
        parameterName: "_csrf",
      }),
      jsonResponse(report),
    );
    const input: ReportInput = {
      reportDate: "2026-12-20",
      holidayType: "WORKDAY",
      startTime: "09:00",
      endTime: "18:00",
      remarks: null,
      workItems: [],
    };

    await expect(api.createReport(input)).rejects.toMatchObject({
      status: 403,
      code: "FORBIDDEN",
    });
    await expect(api.createReport(input)).resolves.toMatchObject({
      reportId: "R001",
    });

    expect(mock.mock.calls[0]?.[0]).toBe("/api/auth/csrf");
    expect(mock.mock.calls[2]?.[0]).toBe("/api/auth/csrf");
    const retryInit = mock.mock.calls[3]?.[1] as RequestInit;
    expect(new Headers(retryInit.headers).get("X-CSRF-TOKEN")).toBe("fresh");
  });

  it("notifies unauthorized requests but does not notify on failed login", async () => {
    const api = await import("./api");
    const unauthorized = vi.fn();
    api.setUnauthorizedHandler(unauthorized);
    const mock = fetchMock(
      jsonResponse(
        { code: "UNAUTHORIZED", message: "再ログインしてください。" },
        401,
      ),
      jsonResponse({
        token: "csrf",
        headerName: "X-CSRF-TOKEN",
        parameterName: "_csrf",
      }),
      jsonResponse(
        { code: "BAD_CREDENTIALS", message: "IDまたはパスワードが違います。" },
        401,
      ),
    );

    await expect(api.currentUser()).rejects.toMatchObject({ status: 401 });
    expect(unauthorized).toHaveBeenCalledWith("再ログインしてください。");

    unauthorized.mockClear();
    await expect(api.login("employee.one", "wrong")).rejects.toMatchObject({
      status: 401,
      code: "BAD_CREDENTIALS",
    });
    expect(unauthorized).not.toHaveBeenCalled();
    expect(mock).toHaveBeenCalledTimes(3);
  });

  it("uses a safe fallback for a non-JSON error response", async () => {
    const api = await import("./api");
    fetchMock(new Response("gateway unavailable", { status: 503 }));

    await expect(api.currentUser()).rejects.toMatchObject({
      status: 503,
      code: "UNKNOWN_ERROR",
      message:
        "サーバーとの通信に失敗しました。時間をおいて再度お試しください。",
    });
  });

  it("loads and validates master data and managed users", async () => {
    const api = await import("./api");
    const masterData = {
      projects: [],
      workCategories: [],
      holidayTypes: [],
      breakTypes: [],
      workTimeTypes: [],
      employees: [],
      groups: [],
    };
    const managed = {
      ...user,
      loginId: "employee.one",
      managerGroupIds: [],
      createdAt: "2026-12-20T00:00:00Z",
      updatedAt: "2026-12-20T00:00:00Z",
    };
    const mock = fetchMock(jsonResponse(masterData), jsonResponse([managed]));

    await expect(api.loadMasterData()).resolves.toEqual(masterData);
    await expect(api.loadManagedUsers()).resolves.toEqual([managed]);
    expect(mock.mock.calls.map((call) => call[0])).toEqual([
      "/api/master-data",
      "/api/admin/users",
    ]);
  });

  it("rejects malformed top-level and nested API data", async () => {
    const api = await import("./api");
    fetchMock(
      jsonResponse({ projects: [] }),
      jsonResponse([{ ...user, loginId: "x", managerGroupIds: [1] }]),
      jsonResponse({ ...report, workItems: null }),
    );

    await expect(api.loadMasterData()).rejects.toMatchObject({
      status: 502,
      code: "INVALID_RESPONSE",
    });
    await expect(api.loadManagedUsers()).rejects.toMatchObject({
      status: 502,
      code: "INVALID_RESPONSE",
    });
    await expect(api.loadReport("R001")).rejects.toMatchObject({
      status: 502,
      code: "INVALID_RESPONSE",
    });
  });

  it("builds report search criteria and encodes report identifiers", async () => {
    const api = await import("./api");
    const mock = fetchMock(jsonResponse([]), jsonResponse(report));
    const criteria: ReportSearchCriteria = {
      month: "2026-12",
      from: "2026-12-01",
      to: "2026-12-15",
      employeeId: "E001",
      groupId: "G001",
      approvalStatus: "PENDING",
      holidayType: "WORKDAY",
    };

    await expect(api.searchReports(criteria)).resolves.toEqual([]);
    await expect(api.loadReport("R/001")).resolves.toMatchObject({
      reportId: "R001",
    });

    const searchUrl = new URL(String(mock.mock.calls[0]?.[0]), "http://local");
    expect(searchUrl.searchParams.get("from")).toBe("2026-12-01");
    expect(searchUrl.searchParams.get("to")).toBe("2026-12-15");
    expect(searchUrl.searchParams.get("month")).toBeNull();
    expect(searchUrl.searchParams.get("employeeId")).toBe("E001");
    expect(searchUrl.searchParams.get("groupId")).toBe("G001");
    expect(searchUrl.searchParams.get("approvalStatus")).toBe("PENDING");
    expect(searchUrl.searchParams.get("holidayType")).toBe("WORKDAY");
    expect(mock.mock.calls[1]?.[0]).toBe("/api/reports/R%2F001");
  });

  it("falls back to month search and rejects non-array report results", async () => {
    const api = await import("./api");
    const mock = fetchMock(jsonResponse([]), jsonResponse({ reports: [] }));
    const criteria: ReportSearchCriteria = {
      month: "2027-01",
      from: "2027-01-01",
      to: "",
      employeeId: "",
      groupId: "",
      approvalStatus: "",
      holidayType: "",
    };

    await api.searchReports(criteria);
    const searchUrl = new URL(String(mock.mock.calls[0]?.[0]), "http://local");
    expect(searchUrl.searchParams.get("month")).toBe("2027-01");
    expect(searchUrl.searchParams.get("from")).toBeNull();
    await expect(api.searchReports(criteria)).rejects.toMatchObject({
      status: 502,
      code: "INVALID_RESPONSE",
    });
  });

  it("creates managed users and updates reports with mutation endpoints", async () => {
    const api = await import("./api");
    const managed = {
      ...user,
      loginId: "employee.two",
      managerGroupIds: [],
      createdAt: "2026-12-20T00:00:00Z",
      updatedAt: "2026-12-20T00:00:00Z",
    };
    const mock = fetchMock(
      jsonResponse({
        token: "csrf",
        headerName: "X-CSRF-TOKEN",
        parameterName: "_csrf",
      }),
      jsonResponse(managed),
      jsonResponse(report),
    );
    const userInput: CreateManagedUserInput = {
      employeeId: "E002",
      loginId: "employee.two",
      userName: "佐藤 花子",
      role: "EMPLOYEE",
      password: "abcdefghijkl",
      groupId: "G001",
      groupName: "第一開発",
      breakTypeId: "B001",
      workTimeTypeId: "W001",
      managerGroupIds: [],
    };
    const reportInput: ReportInput = {
      reportDate: "2026-12-20",
      holidayType: "WORKDAY",
      startTime: "09:00",
      endTime: "18:00",
      remarks: null,
      workItems: [],
    };

    await expect(api.createManagedUser(userInput)).resolves.toMatchObject({
      employeeId: "E001",
    });
    await expect(api.updateReport("R/001", reportInput)).resolves.toMatchObject({
      reportId: "R001",
    });

    expect(mock.mock.calls[1]?.[0]).toBe("/api/admin/users");
    expect((mock.mock.calls[1]?.[1] as RequestInit).method).toBe("POST");
    expect(mock.mock.calls[2]?.[0]).toBe("/api/reports/R%2F001");
    expect((mock.mock.calls[2]?.[1] as RequestInit).method).toBe("PUT");
  });
});
