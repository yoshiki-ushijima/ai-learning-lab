import { beforeEach, describe, expect, it, vi } from "vitest";
import type { User } from "../types";
import { ApiError } from "../api";

const loginMock = vi.hoisted(() => vi.fn());

vi.mock("../api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("../api")>();
  return {
    ...actual,
    login: loginMock,
  };
});

import { renderLogin } from "./login";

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

function root(): HTMLElement {
  const element = document.createElement("div");
  document.body.replaceChildren(element);
  return element;
}

function submit(form: HTMLFormElement): void {
  form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));
}

describe("renderLogin", () => {
  beforeEach(() => {
    loginMock.mockReset();
    document.title = "";
  });

  it("renders a message and toggles password visibility", () => {
    const container = root();
    renderLogin(container, "期限切れです。", { onAuthenticated: vi.fn() });

    const message = container.querySelector<HTMLElement>("#login-message");
    const password = container.querySelector<HTMLInputElement>("#password");
    const toggle = container.querySelector<HTMLButtonElement>("#toggle-password");

    expect(document.title).toBe("ログイン | 日報管理システム");
    expect(message?.hidden).toBe(false);
    expect(message?.textContent).toBe("期限切れです。");

    toggle?.click();
    expect(password?.type).toBe("text");
    expect(toggle?.textContent).toBe("非表示");
    expect(toggle?.getAttribute("aria-pressed")).toBe("true");

    toggle?.click();
    expect(password?.type).toBe("password");
    expect(toggle?.textContent).toBe("表示");
    expect(toggle?.getAttribute("aria-pressed")).toBe("false");
  });

  it("submits credentials and reports the authenticated user", async () => {
    const container = root();
    const onAuthenticated = vi.fn();
    loginMock.mockResolvedValue(employee);
    renderLogin(container, null, { onAuthenticated });

    const loginId = container.querySelector<HTMLInputElement>("#login-id");
    const password = container.querySelector<HTMLInputElement>("#password");
    const submitButton = container.querySelector<HTMLButtonElement>("#login-button");
    if (!loginId || !password || !submitButton) throw new Error("login controls missing");
    loginId.value = "employee.one";
    password.value = "correct horse";

    submit(container.querySelector<HTMLFormElement>("#login-form")!);

    expect(loginMock).toHaveBeenCalledWith("employee.one", "correct horse");
    expect(submitButton.disabled).toBe(true);
    expect(submitButton.textContent).toBe("ログイン中...");
    await vi.waitFor(() => expect(onAuthenticated).toHaveBeenCalledWith(employee));
    expect(password.value).toBe("");
  });

  it("maps API field errors and clears them on input", async () => {
    const container = root();
    loginMock.mockRejectedValue(
      new ApiError(422, {
        code: "VALIDATION_ERROR",
        message: "入力内容を確認してください。",
        fieldErrors: {
          loginId: "ログインIDを確認してください。",
          password: "パスワードを確認してください。",
        },
      }),
    );
    renderLogin(container, null, { onAuthenticated: vi.fn() });

    const form = container.querySelector<HTMLFormElement>("#login-form")!;
    const loginId = container.querySelector<HTMLInputElement>("#login-id")!;
    const password = container.querySelector<HTMLInputElement>("#password")!;
    const message = container.querySelector<HTMLElement>("#login-message")!;
    submit(form);

    await vi.waitFor(() => expect(message.hidden).toBe(false));
    expect(message.textContent).toBe("入力内容を確認してください。");
    expect(loginId.getAttribute("aria-invalid")).toBe("true");
    expect(password.getAttribute("aria-invalid")).toBe("true");
    expect(container.querySelector("#login-id-error")?.textContent).toBe(
      "ログインIDを確認してください。",
    );
    expect(document.activeElement).toBe(loginId);

    loginId.value = "fixed";
    loginId.dispatchEvent(new Event("input", { bubbles: true }));
    expect(loginId.hasAttribute("aria-invalid")).toBe(false);
    expect(container.querySelector<HTMLElement>("#login-id-error")?.hidden).toBe(true);
    expect(message.hidden).toBe(true);
  });

  it("restores controls and shows a safe network error", async () => {
    const container = root();
    loginMock.mockRejectedValue(new Error("offline"));
    renderLogin(container, "previous warning", { onAuthenticated: vi.fn() });

    const password = container.querySelector<HTMLInputElement>("#password")!;
    const toggle = container.querySelector<HTMLButtonElement>("#toggle-password")!;
    const submitButton = container.querySelector<HTMLButtonElement>("#login-button")!;
    const message = container.querySelector<HTMLElement>("#login-message")!;
    password.type = "text";
    submit(container.querySelector<HTMLFormElement>("#login-form")!);

    await vi.waitFor(() => expect(submitButton.disabled).toBe(false));
    expect(password.value).toBe("");
    expect(password.type).toBe("password");
    expect(toggle.textContent).toBe("表示");
    expect(toggle.getAttribute("aria-pressed")).toBe("false");
    expect(message.textContent).toContain("通信状態を確認");
    expect(document.activeElement).toBe(password);
  });
});
