import { afterEach, describe, expect, it, vi } from "vitest";
import { currentUser, loadManagedUsers } from "./api";

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("currentUser", () => {
  it("accepts a valid current-user response", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            userId: "U001",
            employeeId: "E001",
            userName: "山田 太郎",
            role: "EMPLOYEE",
            groupId: "G001",
            groupName: "第一開発グループ",
            breakTypeId: "B001",
            breakTypeName: "標準休憩",
            workTimeTypeId: "W001",
            workTimeTypeName: "標準勤務",
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        ),
      ),
    );

    await expect(currentUser()).resolves.toMatchObject({
      userId: "U001",
      role: "EMPLOYEE",
    });
  });

  describe("loadManagedUsers", () => {
    it("accepts a safe managed-user response without password fields", async () => {
      vi.stubGlobal(
        "fetch",
        vi.fn().mockResolvedValue(
          new Response(
            JSON.stringify([
              {
                userId: "U001",
                employeeId: "A001",
                loginId: "admin.one",
                userName: "管理者 一",
                role: "ADMIN",
                groupId: null,
                groupName: null,
                breakTypeId: null,
                breakTypeName: null,
                workTimeTypeId: null,
                workTimeTypeName: null,
                managerGroupIds: [],
                createdAt: "2026-12-27T00:00:00Z",
                updatedAt: "2026-12-27T00:00:00Z",
              },
            ]),
            { status: 200, headers: { "Content-Type": "application/json" } },
          ),
        ),
      );

      await expect(loadManagedUsers()).resolves.toMatchObject([
        {
          employeeId: "A001",
          role: "ADMIN",
          managerGroupIds: [],
        },
      ]);
    });

    it("rejects an invalid managed-user role", async () => {
      vi.stubGlobal(
        "fetch",
        vi.fn().mockResolvedValue(
          new Response(
            JSON.stringify([
              {
                userId: "U001",
                employeeId: "A001",
                loginId: "admin.one",
                userName: "管理者 一",
                role: "OWNER",
                managerGroupIds: [],
                createdAt: "2026-12-27T00:00:00Z",
                updatedAt: "2026-12-27T00:00:00Z",
              },
            ]),
            { status: 200, headers: { "Content-Type": "application/json" } },
          ),
        ),
      );

      await expect(loadManagedUsers()).rejects.toMatchObject({
        status: 502,
        code: "INVALID_RESPONSE",
      });
    });
  });

  it("rejects an invalid success response", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            userId: "U001",
            userName: "山田 太郎",
            role: "OWNER",
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        ),
      ),
    );

    await expect(currentUser()).rejects.toMatchObject({
      status: 502,
      code: "INVALID_RESPONSE",
    });
  });
});
