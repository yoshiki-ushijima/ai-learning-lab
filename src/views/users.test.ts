import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api";
import type { ManagedUser, MasterData, User } from "../types";

const loadManagedUsersMock = vi.hoisted(() => vi.fn());
const createManagedUserMock = vi.hoisted(() => vi.fn());

vi.mock("../api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("../api")>();
  return {
    ...actual,
    loadManagedUsers: loadManagedUsersMock,
    createManagedUser: createManagedUserMock,
  };
});

import { renderUserManagement } from "./users";

const admin: User = {
  userId: "U000",
  employeeId: "A001",
  userName: "管理者 一",
  role: "ADMIN",
  groupId: null,
  groupName: null,
  breakTypeId: null,
  breakTypeName: null,
  workTimeTypeId: null,
  workTimeTypeName: null,
};

const masters: MasterData = {
  projects: [],
  workCategories: [],
  holidayTypes: [],
  breakTypes: [
    {
      id: "B001",
      name: "標準休憩",
      displayOrder: 1,
      enabled: true,
      periods: [],
    },
    {
      id: "B999",
      name: "無効休憩",
      displayOrder: 2,
      enabled: false,
      periods: [],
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
    {
      id: "W999",
      name: "無効勤務",
      displayOrder: 2,
      enabled: false,
      regularStartMinutes: 540,
      regularEndMinutes: 1080,
      nightStartMinutes: 1320,
      nightEndMinutes: 300,
    },
  ],
  employees: [],
  groups: [
    { id: "G001", name: "第一開発" },
    { id: "G002", name: "第二開発" },
  ],
};

function managedUser(
  overrides: Partial<ManagedUser> & Pick<ManagedUser, "userId" | "employeeId" | "role">,
): ManagedUser {
  return {
    loginId: `${overrides.employeeId.toLowerCase()}.user`,
    userName: `${overrides.employeeId} 利用者`,
    groupId: overrides.role === "EMPLOYEE" ? "G001" : null,
    groupName: overrides.role === "EMPLOYEE" ? "第一開発" : null,
    breakTypeId: overrides.role === "EMPLOYEE" ? "B001" : null,
    breakTypeName: overrides.role === "EMPLOYEE" ? "標準休憩" : null,
    workTimeTypeId: overrides.role === "EMPLOYEE" ? "W001" : null,
    workTimeTypeName: overrides.role === "EMPLOYEE" ? "標準勤務" : null,
    managerGroupIds: [],
    createdAt: "2026-12-20T00:00:00Z",
    updatedAt: "2026-12-20T00:00:00Z",
    ...overrides,
  };
}

function root(): HTMLElement {
  const element = document.createElement("div");
  document.body.replaceChildren(element);
  return element;
}

function setValue(
  rootElement: HTMLElement,
  selector: string,
  value: string,
): void {
  const field = rootElement.querySelector<HTMLInputElement | HTMLSelectElement>(
    selector,
  );
  if (!field) throw new Error(`field missing: ${selector}`);
  field.value = value;
  field.dispatchEvent(new Event("input", { bubbles: true }));
}

function selectRole(container: HTMLElement, role: string): void {
  const select = container.querySelector<HTMLSelectElement>("#user-role")!;
  select.value = role;
  select.dispatchEvent(new Event("change", { bubbles: true }));
}

function fillValidManager(container: HTMLElement): void {
  setValue(container, "#user-employee-id", "M010");
  setValue(container, "#user-login-id", "manager.ten");
  setValue(container, "#user-name", "上長 十");
  selectRole(container, "MANAGER");
  setValue(container, "#initial-password", "abcdefghijkl");
  setValue(container, "#confirm-password", "abcdefghijkl");
}

function submit(form: HTMLFormElement): void {
  form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));
}

describe("renderUserManagement", () => {
  beforeEach(() => {
    loadManagedUsersMock.mockReset();
    createManagedUserMock.mockReset();
  });

  it("renders and sorts the complete managed-user list", async () => {
    const container = root();
    const onLogout = vi.fn();
    loadManagedUsersMock.mockResolvedValue([
      managedUser({ userId: "UE", employeeId: "E001", role: "EMPLOYEE" }),
      managedUser({
        userId: "M2",
        employeeId: "M002",
        role: "MANAGER",
        managerGroupIds: [],
      }),
      managedUser({
        userId: "M1",
        employeeId: "M001",
        role: "MANAGER",
        managerGroupIds: ["G001"],
      }),
      managedUser({ userId: "UA", employeeId: "A000", role: "ADMIN" }),
    ]);

    await renderUserManagement(container, admin, structuredClone(masters), {
      isActive: () => true,
      onLogout,
    });

    expect(document.title).toBe("利用者管理 | 日報管理システム");
    expect(container.textContent).toContain("4件");
    expect(container.textContent).toContain("第一開発");
    expect(container.textContent).toContain("閲覧対象なし");
    const rows = Array.from(
      container.querySelectorAll<HTMLTableRowElement>(".user-table tbody tr"),
    );
    expect(rows.map((row) => row.querySelector("td")?.textContent)).toEqual([
      "A000",
      "M001",
      "M002",
      "E001",
    ]);
    expect(
      container.querySelectorAll<HTMLSelectElement>("#user-break-type option"),
    ).toHaveLength(2);
    expect(
      container.querySelectorAll<HTMLSelectElement>("#user-work-time-type option"),
    ).toHaveLength(2);

    container.querySelector<HTMLButtonElement>("#logout-button")?.click();
    expect(onLogout).toHaveBeenCalledTimes(1);
  });

  it("switches role-specific fields, synchronizes groups, and resets errors", async () => {
    const container = root();
    loadManagedUsersMock.mockResolvedValue([]);
    await renderUserManagement(container, admin, structuredClone(masters), {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    const employeeFields = container.querySelector<HTMLElement>(
      "#employee-role-fields",
    )!;
    const managerFields = container.querySelector<HTMLElement>(
      "#manager-role-fields",
    )!;
    const groupId = container.querySelector<HTMLInputElement>("#user-group-id")!;
    const groupName = container.querySelector<HTMLInputElement>("#user-group-name")!;

    expect(employeeFields.hidden).toBe(false);
    expect(managerFields.hidden).toBe(true);
    setValue(container, "#user-group-id", "G001");
    expect(groupName.value).toBe("第一開発");
    expect(groupName.readOnly).toBe(true);
    setValue(container, "#user-group-id", "G999");
    expect(groupName.value).toBe("");
    expect(groupName.readOnly).toBe(false);

    selectRole(container, "MANAGER");
    expect(employeeFields.hidden).toBe(true);
    expect(managerFields.hidden).toBe(false);
    expect(
      container.querySelectorAll<HTMLInputElement>(
        'input[name="managerGroupIds"]',
      ),
    ).toHaveLength(2);

    submit(container.querySelector<HTMLFormElement>("#user-create-form")!);
    expect(container.querySelector("#user-employee-id-error")?.textContent).toContain(
      "入力してください",
    );
    container.querySelector<HTMLFormElement>("#user-create-form")?.reset();
    await vi.waitFor(() => {
      expect(employeeFields.hidden).toBe(false);
      expect(groupId.value).toBe("");
      expect(container.querySelector<HTMLElement>("#user-employee-id-error")?.hidden)
        .toBe(true);
    });
  });

  it("validates identifiers, password length, UTF-8 bytes, and confirmation", async () => {
    const container = root();
    loadManagedUsersMock.mockResolvedValue([]);
    await renderUserManagement(container, admin, structuredClone(masters), {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    setValue(container, "#user-employee-id", "bad id");
    setValue(container, "#user-login-id", "bad id");
    setValue(container, "#initial-password", "short");
    setValue(container, "#confirm-password", "different");
    submit(container.querySelector<HTMLFormElement>("#user-create-form")!);

    expect(container.querySelector("#user-employee-id-error")?.textContent).toBe(
      "社員IDが不正です。",
    );
    expect(container.querySelector("#user-login-id-error")?.textContent).toBe(
      "ログインIDが不正です。",
    );
    expect(container.querySelector("#initial-password-error")?.textContent).toContain(
      "12文字以上",
    );
    expect(container.querySelector("#confirm-password-error")?.textContent).toContain(
      "一致しません",
    );
    expect(container.querySelector("#user-group-id-error")?.textContent).toContain(
      "入力してください",
    );
    expect(document.activeElement).toBe(
      container.querySelector("#user-employee-id"),
    );

    selectRole(container, "ADMIN");
    setValue(container, "#user-employee-id", "A010");
    setValue(container, "#user-login-id", "admin.ten");
    setValue(container, "#user-name", "管理者 十");
    const tooLong = "あ".repeat(25);
    setValue(container, "#initial-password", tooLong);
    setValue(container, "#confirm-password", tooLong);
    submit(container.querySelector<HTMLFormElement>("#user-create-form")!);

    expect(container.querySelector("#initial-password-error")?.textContent).toContain(
      "72バイト",
    );
    expect(createManagedUserMock).not.toHaveBeenCalled();
  });

  it("creates an employee and adds new group and employee options", async () => {
    const container = root();
    const mutableMasters = structuredClone(masters);
    const created = managedUser({
      userId: "U010",
      employeeId: "E010",
      loginId: "employee.ten",
      userName: "社員 十",
      role: "EMPLOYEE",
      groupId: "G003",
      groupName: "第三開発",
      managerGroupIds: [],
    });
    loadManagedUsersMock.mockResolvedValue([]);
    createManagedUserMock.mockResolvedValue(created);
    await renderUserManagement(container, admin, mutableMasters, {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    setValue(container, "#user-employee-id", "E010");
    setValue(container, "#user-login-id", "employee.ten");
    setValue(container, "#user-name", "社員 十");
    setValue(container, "#initial-password", "abcdefghijkl");
    setValue(container, "#confirm-password", "abcdefghijkl");
    setValue(container, "#user-group-id", "G003");
    setValue(container, "#user-group-name", "第三開発");
    setValue(container, "#user-break-type", "B001");
    setValue(container, "#user-work-time-type", "W001");
    submit(container.querySelector<HTMLFormElement>("#user-create-form")!);

    await vi.waitFor(() =>
      expect(container.querySelector(".user-form-success")?.textContent).toContain(
        "社員 十を登録しました。",
      ),
    );
    expect(createManagedUserMock).toHaveBeenCalledWith({
      employeeId: "E010",
      loginId: "employee.ten",
      userName: "社員 十",
      role: "EMPLOYEE",
      password: "abcdefghijkl",
      groupId: "G003",
      groupName: "第三開発",
      breakTypeId: "B001",
      workTimeTypeId: "W001",
      managerGroupIds: [],
    });
    expect(mutableMasters.groups).toContainEqual({
      id: "G003",
      name: "第三開発",
    });
    expect(mutableMasters.employees).toContainEqual(
      expect.objectContaining({ employeeId: "E010", groupId: "G003" }),
    );
    expect(document.activeElement?.id).toBe("page-title");
  });

  it("creates a manager with selected group visibility", async () => {
    const container = root();
    const created = managedUser({
      userId: "UM10",
      employeeId: "M010",
      loginId: "manager.ten",
      userName: "上長 十",
      role: "MANAGER",
      managerGroupIds: ["G001", "G002"],
    });
    loadManagedUsersMock.mockResolvedValue([]);
    createManagedUserMock.mockResolvedValue(created);
    await renderUserManagement(container, admin, structuredClone(masters), {
      isActive: () => true,
      onLogout: vi.fn(),
    });
    fillValidManager(container);
    for (const checkbox of container.querySelectorAll<HTMLInputElement>(
      'input[name="managerGroupIds"]',
    )) {
      checkbox.checked = true;
      checkbox.dispatchEvent(new Event("change", { bubbles: true }));
    }
    submit(container.querySelector<HTMLFormElement>("#user-create-form")!);

    await vi.waitFor(() =>
      expect(container.querySelector(".user-form-success")).not.toBeNull(),
    );
    expect(createManagedUserMock).toHaveBeenCalledWith(
      expect.objectContaining({
        role: "MANAGER",
        groupId: null,
        groupName: null,
        breakTypeId: null,
        workTimeTypeId: null,
        managerGroupIds: ["G001", "G002"],
      }),
    );
    expect(container.textContent).toContain("第一開発、第二開発");
  });

  it("restores controls and displays network and API field errors", async () => {
    const container = root();
    loadManagedUsersMock.mockResolvedValue([]);
    createManagedUserMock
      .mockRejectedValueOnce(new Error("offline"))
      .mockRejectedValueOnce(
        new ApiError(422, {
          code: "VALIDATION_ERROR",
          message: "利用者情報を確認してください。",
          fieldErrors: {
            userName: "利用者名を確認してください。",
            managerGroupIds: "閲覧対象を選択してください。",
          },
        }),
      );
    await renderUserManagement(container, admin, structuredClone(masters), {
      isActive: () => true,
      onLogout: vi.fn(),
    });
    fillValidManager(container);
    const form = container.querySelector<HTMLFormElement>("#user-create-form")!;
    const message = container.querySelector<HTMLElement>("#user-form-message")!;
    const submitButton = container.querySelector<HTMLButtonElement>(
      "#create-user-button",
    )!;

    submit(form);
    await vi.waitFor(() => expect(message.hidden).toBe(false));
    expect(message.textContent).toContain("通信状態を確認");
    expect(submitButton.disabled).toBe(false);
    expect(submitButton.textContent).toBe("登録する");

    submit(form);
    await vi.waitFor(() =>
      expect(message.textContent).toBe("利用者情報を確認してください。"),
    );
    expect(container.querySelector("#user-name-error")?.textContent).toBe(
      "利用者名を確認してください。",
    );
    expect(container.querySelector("#manager-group-ids-error")?.textContent).toBe(
      "閲覧対象を選択してください。",
    );
  });

  it("renders an empty-list note and retries a load failure", async () => {
    const container = root();
    loadManagedUsersMock
      .mockRejectedValueOnce(new Error("利用者一覧を取得できません。"))
      .mockResolvedValueOnce([]);
    const noGroups = { ...structuredClone(masters), groups: [] };
    await renderUserManagement(container, admin, noGroups, {
      isActive: () => true,
      onLogout: vi.fn(),
    });

    expect(container.querySelector("[role='alert']")?.textContent).toContain(
      "利用者一覧を取得できません。",
    );
    container.querySelector<HTMLButtonElement>("#retry-button")?.click();
    await vi.waitFor(() =>
      expect(container.textContent).toContain("利用者はまだ登録されていません。"),
    );
    expect(container.textContent).toContain("現在、選択できるグループがありません。");
  });
});
