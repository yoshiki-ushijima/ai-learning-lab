import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type {
  MasterData,
  ReportSearchCriteria,
  ReportSummary,
  User,
} from "../types";

const searchReportsMock = vi.hoisted(() => vi.fn());

vi.mock("../api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("../api")>();
  return {
    ...actual,
    searchReports: searchReportsMock,
  };
});

import { renderReports, resetReportListState } from "./reports";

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
  userId: "U100",
  employeeId: "M001",
  userName: "鈴木 上長",
  role: "MANAGER",
  breakTypeId: null,
  breakTypeName: null,
  workTimeTypeId: null,
  workTimeTypeName: null,
};

const masters: MasterData = {
  projects: [{ id: "P001", name: "案件A", displayOrder: 1 }],
  workCategories: [{ id: "C001", name: "実装", displayOrder: 1 }],
  holidayTypes: [
    {
      id: "H001",
      name: "出勤",
      displayOrder: 1,
      code: "WORKDAY",
      requiresWorkTime: true,
      allowsWorkItems: true,
      enabled: true,
    },
  ],
  breakTypes: [
    {
      id: "B001",
      name: "標準休憩",
      displayOrder: 1,
      enabled: true,
      periods: [{ startMinutes: 720, endMinutes: 780 }],
    },
  ],
  workTimeTypes: [
    {
      id: "W001",
      name: "標準勤務",
      displayOrder: 1,
      enabled: true,
      regularStartMinutes: 540,
      regularEndMinutes: 1080,
      nightStartMinutes: 1320,
      nightEndMinutes: 300,
    },
  ],
  employees: [
    {
      userId: "U001",
      employeeId: "E001",
      name: "山田 太郎",
      groupId: "G001",
      groupName: "第一開発",
    },
    {
      userId: "U002",
      employeeId: "E002",
      name: "佐藤 花子",
      groupId: "G002",
      groupName: "第二開発",
    },
  ],
  groups: [
    { id: "G001", name: "第一開発" },
    { id: "G002", name: "第二開発" },
  ],
};

const reports: ReportSummary[] = [
  {
    reportId: "R/001",
    employeeUserId: "U001",
    employeeId: "E001",
    employeeName: "山田 太郎",
    groupId: "G001",
    groupName: "第一開発",
    reportDate: "2026-12-01",
    holidayType: "WORKDAY",
    holidayTypeName: "出勤",
    workMinutes: 480,
    totalWorkItemMinutes: 450,
    approvalStatus: "REJECTED",
    submittedAt: "2026-12-01T09:00:00Z",
    approverName: null,
    approvedAt: null,
  },
  {
    reportId: "R002",
    employeeUserId: "U001",
    employeeId: "E001",
    employeeName: "山田 太郎",
    groupId: "G001",
    groupName: "第一開発",
    reportDate: "2026-12-02",
    holidayType: "WORKDAY",
    holidayTypeName: "出勤",
    workMinutes: 420,
    totalWorkItemMinutes: 420,
    approvalStatus: "APPROVED",
    submittedAt: "2026-12-02T09:00:00Z",
    approverName: "鈴木 上長",
    approvedAt: "2026-12-03T01:00:00Z",
  },
];

function criteria(): ReportSearchCriteria {
  return {
    month: "2026-12",
    from: "",
    to: "",
    employeeId: "",
    groupId: "",
    approvalStatus: "",
    holidayType: "",
  };
}

function root(): HTMLElement {
  const element = document.createElement("div");
  document.body.replaceChildren(element);
  return element;
}

describe("renderReports", () => {
  beforeEach(() => {
    searchReportsMock.mockReset();
    resetReportListState();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("renders employee calendar, editable rows, and submits filters", async () => {
    const container = root();
    const state = criteria();
    const onLogout = vi.fn();
    searchReportsMock.mockResolvedValue(reports);

    await renderReports(container, employee, masters, state, {
      isActive: () => true,
      onLogout,
    });

    expect(document.title).toBe("日報カレンダー・一覧 | 日報管理システム");
    expect(container.querySelector("#group-id")).toBeNull();
    expect(container.querySelector('a[href="#/reports/new"]')).not.toBeNull();
    expect(container.querySelector('a[href="#/reports/R%2F001/edit"]')).not.toBeNull();
    expect(container.querySelector('a[href="#/reports/R002"]')).not.toBeNull();
    expect(container.textContent).toContain("2件");
    expect(container.querySelectorAll(".calendar-day:not(.blank)")).toHaveLength(31);
    expect(container.querySelector('a[href="#/reports/new?date=2026-12-03"]')).not.toBeNull();

    container.querySelector<HTMLInputElement>("#from")!.value = "2026-12-01";
    container.querySelector<HTMLInputElement>("#to")!.value = "2026-12-15";
    container.querySelector<HTMLSelectElement>("#approval-status")!.value = "REJECTED";
    container.querySelector<HTMLSelectElement>("#holiday-type")!.value = "WORKDAY";
    container.querySelector<HTMLFormElement>("#filter-form")!.dispatchEvent(
      new Event("submit", { bubbles: true, cancelable: true }),
    );

    await vi.waitFor(() => {
      expect(state.from).toBe("2026-12-01");
      expect(
        container.querySelector<HTMLSelectElement>("#approval-status")?.value,
      ).toBe("REJECTED");
    });
    expect(state).toMatchObject({
      to: "2026-12-15",
      approvalStatus: "REJECTED",
      holidayType: "WORKDAY",
    });
    expect(searchReportsMock).toHaveBeenCalledWith(
      expect.objectContaining({ from: "2026-12-01", approvalStatus: "REJECTED" }),
    );

    container.querySelector<HTMLButtonElement>("#logout-button")?.click();
    expect(onLogout).toHaveBeenCalledTimes(1);
  });

  it("provides role-specific filters and narrows employees by group", async () => {
    const container = root();
    searchReportsMock.mockResolvedValue([]);

    await renderReports(container, manager, masters, criteria(), {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    expect(container.querySelector('a[href="#/reports/new"]')).toBeNull();
    expect(container.textContent).toContain("該当する日報はありません。");
    expect(container.querySelectorAll("#employee-id option")).toHaveLength(3);

    const group = container.querySelector<HTMLSelectElement>("#group-id")!;
    const employees = container.querySelector<HTMLSelectElement>("#employee-id")!;
    group.value = "G002";
    group.dispatchEvent(new Event("change", { bubbles: true }));

    expect(Array.from(employees.options).map((option) => option.value)).toEqual([
      "",
      "E002",
    ]);

    group.value = "";
    group.dispatchEvent(new Event("change", { bubbles: true }));
    expect(Array.from(employees.options).map((option) => option.value)).toEqual([
      "",
      "E001",
      "E002",
    ]);
  });

  it("preserves position and navigates calendar months", async () => {
    const container = root();
    const requestFrame = vi.fn((callback: FrameRequestCallback) => {
      callback(0);
      return 1;
    });
    const scrollTo = vi.fn();
    vi.stubGlobal("requestAnimationFrame", requestFrame);
    vi.stubGlobal("scrollTo", scrollTo);
    searchReportsMock.mockResolvedValue(reports);

    await renderReports(container, employee, masters, criteria(), {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    const reportLink = container.querySelector<HTMLAnchorElement>(
      'a[href="#/reports/R%2F001"]',
    );
    reportLink?.click();
    container.querySelector<HTMLButtonElement>("#next-month")?.click();

    await vi.waitFor(() => {
      expect(container.querySelector(".calendar-grid")?.getAttribute("aria-label"))
        .toContain("2027-01");
    });
    expect(searchReportsMock).toHaveBeenCalledWith(
      expect.objectContaining({ month: "2027-01", from: "", to: "" }),
    );
    expect(requestFrame).toHaveBeenCalled();
    expect(scrollTo).toHaveBeenCalled();

    container.querySelector<HTMLButtonElement>("#previous-month")?.click();
    await vi.waitFor(() => {
      expect(container.querySelector(".calendar-grid")?.getAttribute("aria-label"))
        .toContain("2026-12");
    });
  });

  it("clears filter state and retries errors", async () => {
    const container = root();
    const state = {
      ...criteria(),
      from: "2026-12-01",
      to: "2026-12-31",
      employeeId: "E001",
      groupId: "G001",
      approvalStatus: "PENDING" as const,
      holidayType: "WORKDAY" as const,
    };
    searchReportsMock
      .mockRejectedValueOnce(new Error("検索に失敗しました。"))
      .mockResolvedValue([]);

    await renderReports(container, manager, masters, state, {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    expect(container.querySelector("[role='alert']")?.textContent).toContain(
      "検索に失敗しました。",
    );
    container.querySelector<HTMLButtonElement>("#retry-button")?.click();
    await vi.waitFor(() =>
      expect(container.querySelector<HTMLInputElement>("#from")?.value).toBe(
        "2026-12-01",
      ),
    );

    container.querySelector<HTMLButtonElement>("#reset-filter")?.click();
    await vi.waitFor(() => expect(state.from).toBe(""));
    expect(state).toMatchObject({
      to: "",
      employeeId: "",
      groupId: "",
      approvalStatus: "",
      holidayType: "",
    });
  });
});
