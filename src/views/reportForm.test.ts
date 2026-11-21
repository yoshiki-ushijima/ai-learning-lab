import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api";
import type { MasterData, ReportDetail, User } from "../types";

const loadReportMock = vi.hoisted(() => vi.fn());
const createReportMock = vi.hoisted(() => vi.fn());
const updateReportMock = vi.hoisted(() => vi.fn());

vi.mock("../api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("../api")>();
  return {
    ...actual,
    loadReport: loadReportMock,
    createReport: createReportMock,
    updateReport: updateReportMock,
  };
});

import { renderReportForm } from "./reportForm";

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
    {
      id: "H002",
      name: "休日",
      displayOrder: 2,
      code: "HOLIDAY",
      requiresWorkTime: false,
      allowsWorkItems: true,
      enabled: true,
    },
    {
      id: "H003",
      name: "有休",
      displayOrder: 3,
      code: "PAID_LEAVE",
      requiresWorkTime: false,
      allowsWorkItems: false,
      enabled: true,
    },
    {
      id: "H004",
      name: "旧区分",
      displayOrder: 4,
      code: "AM_OFF",
      requiresWorkTime: false,
      allowsWorkItems: false,
      enabled: false,
    },
  ],
  breakTypes: [
    {
      id: "B001",
      name: "昼休み付き",
      displayOrder: 1,
      enabled: true,
      periods: [
        { startMinutes: 720, endMinutes: 780 },
        { startMinutes: 1020, endMinutes: 1030 },
      ],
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
  employees: [],
  groups: [{ id: "G001", name: "第一開発" }],
};

const savedReport: ReportDetail = {
  reportId: "R001",
  employeeUserId: "U001",
  employeeId: "E001",
  employeeName: "山田 太郎",
  groupId: "G001",
  groupName: "第一開発",
  reportDate: "2026-12-20",
  holidayType: "AM_OFF",
  holidayTypeName: "午前休",
  workMinutes: 420,
  totalWorkItemMinutes: 390,
  approvalStatus: "REJECTED",
  submittedAt: "2026-12-20T09:00:00Z",
  approverName: null,
  approvedAt: null,
  breakTypeId: "B001",
  breakTypeName: "旧休憩",
  workTimeTypeId: "W001",
  workTimeTypeName: "旧勤務",
  startTime: "09:00",
  endTime: "17:00",
  breakMinutes: 60,
  regularWorkMinutes: 420,
  overtimeWorkMinutes: 0,
  nightWorkMinutes: 0,
  remarks: "修正前",
  rejectorName: "鈴木 上長",
  rejectedAt: "2026-12-21T01:00:00Z",
  rejectComment: "時間を見直してください。",
  workItems: [
    {
      workItemId: "I001",
      projectId: "P001",
      projectName: "案件A",
      workCategoryId: "C001",
      workCategoryName: "実装",
      workMinutes: 390,
      displayOrder: 1,
    },
  ],
};

function root(): HTMLElement {
  const element = document.createElement("div");
  document.body.replaceChildren(element);
  return element;
}

function submit(form: HTMLFormElement): void {
  form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));
}

function setValue(
  rootElement: HTMLElement,
  selector: string,
  value: string,
  eventName = "input",
): void {
  const control = rootElement.querySelector<HTMLInputElement | HTMLSelectElement>(
    selector,
  );
  if (!control) throw new Error(`control missing: ${selector}`);
  control.value = value;
  control.dispatchEvent(new Event(eventName, { bubbles: true }));
}

describe("renderReportForm", () => {
  beforeEach(() => {
    loadReportMock.mockReset();
    createReportMock.mockReset();
    updateReportMock.mockReset();
  });

  it("renders a dated form, calculates time, and manages work items", async () => {
    const container = root();
    await renderReportForm(
      container,
      employee,
      masters,
      null,
      "date=2026-12-10&ignored=value",
      {
        isActive: () => true,
        onLogout: vi.fn(),
        onSaved: vi.fn(),
        onRetry: vi.fn(),
      },
    );

    expect(document.title).toBe("日報登録 | 日報管理システム");
    expect(container.querySelector<HTMLInputElement>("#report-date")?.value).toBe(
      "2026-12-10",
    );
    expect(container.textContent).toContain("昼休み付き");
    expect(
      Array.from(
        container.querySelector<HTMLSelectElement>("#report-holiday-type")!.options,
      ).map((option) => option.value),
    ).not.toContain("AM_OFF");

    setValue(container, "#start-time", "09:00");
    setValue(container, "#end-time", "18:00");
    expect(container.querySelector("#break-minutes")?.textContent).toBe("1:10");
    expect(container.querySelector("#work-minutes")?.textContent).toBe("7:50");
    expect(container.querySelector("#regular-minutes")?.textContent).toBe("7:50");

    setValue(container, "#project-0", "P001");
    setValue(container, "#category-0", "C001");
    setValue(container, "#duration-0", "130");
    container.querySelector<HTMLInputElement>("#duration-0")?.dispatchEvent(
      new Event("blur"),
    );
    expect(container.querySelector<HTMLInputElement>("#duration-0")?.value).toBe(
      "1:30",
    );
    expect(container.querySelector("#item-total")?.textContent).toBe("1:30");

    container.querySelector<HTMLButtonElement>("#add-work-item")?.click();
    expect(container.querySelectorAll("[data-item-index]")).toHaveLength(2);
    expect(
      container.querySelector<HTMLButtonElement>("[data-remove-item='0']")?.disabled,
    ).toBe(false);
    container.querySelector<HTMLButtonElement>("[data-remove-item='0']")?.click();
    expect(container.querySelectorAll("[data-item-index]")).toHaveLength(1);
    expect(
      container.querySelector<HTMLButtonElement>("[data-remove-item='0']")?.disabled,
    ).toBe(true);
  });

  it("toggles holiday work and disables unavailable time controls", async () => {
    const container = root();
    await renderReportForm(container, employee, masters, null, "", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved: vi.fn(),
      onRetry: vi.fn(),
    });

    const holiday = container.querySelector<HTMLSelectElement>(
      "#report-holiday-type",
    )!;
    const holidayWork = container.querySelector<HTMLInputElement>("#holiday-work")!;
    const field = container.querySelector<HTMLElement>("#holiday-work-field")!;
    const startTime = container.querySelector<HTMLInputElement>("#start-time")!;
    const endTime = container.querySelector<HTMLInputElement>("#end-time")!;
    const workItems = container.querySelector<HTMLElement>("#work-items-panel")!;

    holiday.value = "PAID_LEAVE";
    holiday.dispatchEvent(new Event("change", { bubbles: true }));
    expect(field.hidden).toBe(true);
    expect(holidayWork.checked).toBe(false);
    expect(startTime.disabled).toBe(true);
    expect(endTime.disabled).toBe(true);
    expect(workItems.hidden).toBe(true);

    holiday.value = "HOLIDAY";
    holiday.dispatchEvent(new Event("change", { bubbles: true }));
    expect(field.hidden).toBe(false);
    expect(startTime.disabled).toBe(true);
    holidayWork.checked = true;
    holidayWork.dispatchEvent(new Event("change", { bubbles: true }));
    expect(startTime.disabled).toBe(false);
    expect(workItems.hidden).toBe(false);
  });

  it("rejects an invalid duration before calling the API", async () => {
    const container = root();
    await renderReportForm(container, employee, masters, null, "", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved: vi.fn(),
      onRetry: vi.fn(),
    });

    setValue(container, "#duration-0", "1:75");
    submit(container.querySelector<HTMLFormElement>("#report-form")!);

    const error = container.querySelector<HTMLElement>("#work-items-error")!;
    expect(error.hidden).toBe(false);
    expect(error.textContent).toContain("00〜59");
    expect(createReportMock).not.toHaveBeenCalled();
  });

  it("creates a report with parsed work time and a null date-independent state", async () => {
    const container = root();
    const onSaved = vi.fn();
    createReportMock.mockResolvedValue(savedReport);
    await renderReportForm(container, employee, masters, null, "not-a-date", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved,
      onRetry: vi.fn(),
    });

    setValue(container, "#report-date", "2026-12-22");
    setValue(container, "#start-time", "08:30");
    setValue(container, "#end-time", "17:30");
    setValue(container, "#remarks", "  ");
    setValue(container, "#project-0", "P001");
    setValue(container, "#category-0", "C001");
    setValue(container, "#duration-0", "800");
    submit(container.querySelector<HTMLFormElement>("#report-form")!);

    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1));
    expect(createReportMock).toHaveBeenCalledWith({
      reportDate: "2026-12-22",
      holidayType: "WORKDAY",
      startTime: "08:30",
      endTime: "17:30",
      remarks: "  ",
      workItems: [
        {
          projectId: "P001",
          workCategoryId: "C001",
          workMinutes: 480,
        },
      ],
    });
  });

  it("creates a no-work report without sending disabled fields", async () => {
    const container = root();
    createReportMock.mockResolvedValue(savedReport);
    await renderReportForm(container, employee, masters, null, "", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved: vi.fn(),
      onRetry: vi.fn(),
    });

    const holiday = container.querySelector<HTMLSelectElement>(
      "#report-holiday-type",
    )!;
    holiday.value = "PAID_LEAVE";
    holiday.dispatchEvent(new Event("change", { bubbles: true }));
    setValue(container, "#duration-0", "invalid");
    submit(container.querySelector<HTMLFormElement>("#report-form")!);

    await vi.waitFor(() => expect(createReportMock).toHaveBeenCalledTimes(1));
    expect(createReportMock).toHaveBeenCalledWith(
      expect.objectContaining({
        holidayType: "PAID_LEAVE",
        startTime: null,
        endTime: null,
        workItems: [],
      }),
    );
  });

  it("loads rejected reports and updates editable saved data", async () => {
    const container = root();
    const onSaved = vi.fn();
    loadReportMock.mockResolvedValue(savedReport);
    updateReportMock.mockResolvedValue(savedReport);

    await renderReportForm(container, employee, masters, "R001", "", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved,
      onRetry: vi.fn(),
    });

    expect(loadReportMock).toHaveBeenCalledWith("R001");
    expect(container.textContent).toContain("保存済みの日報情報");
    expect(container.textContent).toContain("時間を見直してください。");
    expect(container.textContent).toContain("12:00〜13:00");
    expect(container.querySelector<HTMLInputElement>("#duration-0")?.value).toBe(
      "6:30",
    );
    expect(
      container.querySelector<HTMLSelectElement>("#report-holiday-type")?.value,
    ).toBe("AM_OFF");

    setValue(container, "#duration-0", "6:00");
    setValue(container, "#remarks", "修正済み");
    submit(container.querySelector<HTMLFormElement>("#report-form")!);

    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledTimes(1));
    expect(updateReportMock).toHaveBeenCalledWith(
      "R001",
      expect.objectContaining({
        remarks: "修正済み",
        workItems: [
          {
            projectId: "P001",
            workCategoryId: "C001",
            workMinutes: 360,
          },
        ],
      }),
    );
  });

  it("renders edit authorization failures with retry and logout actions", async () => {
    const container = root();
    const onRetry = vi.fn();
    const onLogout = vi.fn();
    loadReportMock.mockResolvedValue({
      ...savedReport,
      employeeUserId: "someone-else",
    });

    await renderReportForm(container, employee, masters, "R001", "", {
      isActive: () => true,
      onLogout,
      onSaved: vi.fn(),
      onRetry,
    });

    expect(container.querySelector("[role='alert']")?.textContent).toContain(
      "編集する権限がありません。",
    );
    container.querySelector<HTMLButtonElement>("#retry-button")?.click();
    container.querySelector<HTMLButtonElement>("#logout-button")?.click();
    expect(onRetry).toHaveBeenCalledTimes(1);
    expect(onLogout).toHaveBeenCalledTimes(1);
  });

  it("shows API field errors and restores the save action", async () => {
    const container = root();
    createReportMock.mockRejectedValue(
      new ApiError(422, {
        code: "VALIDATION_ERROR",
        message: "日報の入力を確認してください。",
        fieldErrors: {
          reportDate: "日付を確認してください。",
          endTime: "終了時刻を確認してください。",
          workItems: "明細を確認してください。",
        },
      }),
    );
    await renderReportForm(container, employee, masters, null, "", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved: vi.fn(),
      onRetry: vi.fn(),
    });

    setValue(container, "#duration-0", "1:00");
    submit(container.querySelector<HTMLFormElement>("#report-form")!);

    const message = container.querySelector<HTMLElement>("#form-message")!;
    await vi.waitFor(() => expect(createReportMock).toHaveBeenCalledTimes(1));
    await vi.waitFor(() => expect(message.hidden).toBe(false));
    expect(message.textContent).toBe("日報の入力を確認してください。");
    expect(container.querySelector("#report-date-error")?.textContent).toBe(
      "日付を確認してください。",
    );
    expect(container.querySelector("#end-time-error")?.textContent).toBe(
      "終了時刻を確認してください。",
    );
    expect(container.querySelector("#work-items-error")?.textContent).toBe(
      "明細を確認してください。",
    );
    expect(container.querySelector<HTMLButtonElement>("#save-button")?.disabled).toBe(
      false,
    );
  });

  it("keeps form values when a non-API save failure occurs", async () => {
    const container = root();
    createReportMock.mockRejectedValue(new Error("connection lost"));
    await renderReportForm(container, employee, masters, null, "", {
      isActive: () => true,
      onLogout: vi.fn(),
      onSaved: vi.fn(),
      onRetry: vi.fn(),
    });

    setValue(container, "#duration-0", "30");
    setValue(container, "#remarks", "保持する入力");
    submit(container.querySelector<HTMLFormElement>("#report-form")!);

    const message = container.querySelector<HTMLElement>("#form-message")!;
    await vi.waitFor(() => expect(createReportMock).toHaveBeenCalledTimes(1));
    await vi.waitFor(() => expect(message.hidden).toBe(false));
    expect(message.textContent).toContain("入力を残しています");
    expect(container.querySelector<HTMLTextAreaElement>("#remarks")?.value).toBe(
      "保持する入力",
    );
    expect(container.querySelector<HTMLButtonElement>("#save-button")?.textContent).toBe(
      "保存",
    );
  });
});
