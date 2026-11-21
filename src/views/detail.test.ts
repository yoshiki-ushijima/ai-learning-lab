import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { ReportDetail, User } from "../types";

const loadReportMock = vi.hoisted(() => vi.fn());

vi.mock("../api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("../api")>();
  return {
    ...actual,
    loadReport: loadReportMock,
  };
});

import { renderReportDetail } from "./detail";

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

const report: ReportDetail = {
  reportId: "R/001",
  employeeUserId: "U001",
  employeeId: "E001",
  employeeName: "山田 太郎",
  groupId: "G001",
  groupName: "第一開発",
  reportDate: "2026-12-28",
  holidayType: "WORKDAY",
  holidayTypeName: "出勤",
  workMinutes: 480,
  totalWorkItemMinutes: 450,
  approvalStatus: "REJECTED",
  submittedAt: "2026-12-28T09:00:00Z",
  approverName: null,
  approvedAt: null,
  breakTypeId: "B001",
  breakTypeName: "標準休憩",
  workTimeTypeId: "W001",
  workTimeTypeName: "標準勤務",
  startTime: "09:00",
  endTime: "18:00",
  breakMinutes: 60,
  regularWorkMinutes: 420,
  overtimeWorkMinutes: 60,
  nightWorkMinutes: 0,
  remarks: "  調査対応\n確認済み  ",
  rejectorName: "鈴木 上長",
  rejectedAt: "2026-12-29T01:00:00Z",
  rejectComment: "<修正してください>",
  workItems: [
    {
      workItemId: "I001",
      projectId: "P001",
      projectName: "案件A",
      workCategoryId: "C001",
      workCategoryName: "実装",
      workMinutes: 450,
      displayOrder: 1,
    },
  ],
};

function root(): HTMLElement {
  const element = document.createElement("div");
  document.body.replaceChildren(element);
  return element;
}

describe("renderReportDetail", () => {
  beforeEach(() => {
    loadReportMock.mockReset();
  });

  afterEach(() => {
    vi.clearAllMocks();
  });

  it("renders saved details, rejection information, and edit actions", async () => {
    const container = root();
    const onLogout = vi.fn();
    loadReportMock.mockResolvedValue(report);

    await renderReportDetail(container, employee, "R/001", {
      isActive: () => true,
      onLogout,
      onRetry: vi.fn(),
    });

    expect(loadReportMock).toHaveBeenCalledWith("R/001");
    expect(document.title).toBe("日報詳細 | 日報管理システム");
    expect(container.textContent).toContain("差戻し");
    expect(container.textContent).toContain("調査対応");
    expect(container.textContent).toContain("<修正してください>");
    expect(container.querySelector<HTMLAnchorElement>('a[href="#/reports/R%2F001/edit"]'))
      .not.toBeNull();
    expect(container.textContent).toContain("案件A");
    expect(container.textContent).toContain("7:30");

    container.querySelector<HTMLButtonElement>("#logout-button")?.click();
    expect(onLogout).toHaveBeenCalledTimes(1);
  });

  it("shows an empty work-items state for a report that cannot be edited", async () => {
    const container = root();
    const viewer: User = { ...employee, userId: "U999", role: "MANAGER" };
    loadReportMock.mockResolvedValue({
      ...report,
      approvalStatus: "APPROVED",
      remarks: null,
      workItems: [],
    });

    await renderReportDetail(container, viewer, "R001", {
      isActive: () => true,
      onLogout: vi.fn(),
      onRetry: vi.fn(),
    });

    expect(container.textContent).toContain("作業明細はありません。");
    expect(container.textContent).toContain("—");
    expect(container.querySelector('a[href$="/edit"]')).toBeNull();
  });

  it("renders and retries a load failure", async () => {
    const container = root();
    const onRetry = vi.fn();
    loadReportMock.mockRejectedValue(new Error("日報を取得できません。"));

    await renderReportDetail(container, employee, "missing", {
      isActive: () => true,
      onLogout: vi.fn(),
      onRetry,
    });

    expect(container.querySelector("[role='alert']")?.textContent).toContain(
      "日報を取得できません。",
    );
    container.querySelector<HTMLButtonElement>("#retry-button")?.click();
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it("does not replace the view when the route becomes inactive", async () => {
    const container = root();
    container.innerHTML = "<p>still loading</p>";
    loadReportMock.mockResolvedValue(report);

    await renderReportDetail(container, employee, "R001", {
      isActive: () => false,
      onLogout: vi.fn(),
      onRetry: vi.fn(),
    });

    expect(container.textContent).toContain("読み込み中...");
    expect(container.textContent).not.toContain("保存された日報ヘッダ");
  });
});
