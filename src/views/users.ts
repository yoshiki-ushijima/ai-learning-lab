import {
  ApiError,
  createManagedUser,
  loadManagedUsers,
} from "../api";
import { escapeHtml, optionsMarkup, requiredElement } from "../dom";
import {
  formatJapanTimestamp,
  roleLabel,
} from "../format";
import type {
  CreateManagedUserInput,
  ManagedUser,
  MasterData,
  User,
  UserRole,
} from "../types";
import { appShell, errorPanel, loadingShell } from "./shell";

export interface UserManagementCallbacks {
  isActive: () => boolean;
  onLogout: () => void;
}

const roleOrder: Record<UserRole, number> = {
  ADMIN: 0,
  MANAGER: 1,
  EMPLOYEE: 2,
};

function sortedUsers(users: ManagedUser[]): ManagedUser[] {
  return [...users].sort((left, right) =>
    roleOrder[left.role] - roleOrder[right.role]
    || left.employeeId.localeCompare(right.employeeId, "ja")
    || left.userId.localeCompare(right.userId)
  );
}

function fieldErrorMarkup(id: string): string {
  return `<p class="field-error" id="${id}-error" hidden></p>`;
}

function groupLabel(
  groupId: string,
  masters: MasterData,
): string {
  const group = masters.groups.find((candidate) => candidate.id === groupId);
  return group?.name ?? groupId;
}

function userRows(users: ManagedUser[], masters: MasterData): string {
  if (users.length === 0) {
    return `
      <tr>
        <td class="empty-state" colspan="9">
          利用者はまだ登録されていません。
        </td>
      </tr>
    `;
  }
  return sortedUsers(users).map((managedUser) => {
    const managerGroups = managedUser.managerGroupIds.length > 0
      ? managedUser.managerGroupIds
          .map((groupId) => groupLabel(groupId, masters))
          .join("、")
      : managedUser.role === "MANAGER" ? "閲覧対象なし" : "—";
    return `
      <tr>
        <td>${escapeHtml(managedUser.employeeId)}</td>
        <td>${escapeHtml(managedUser.userName)}</td>
        <td><code>${escapeHtml(managedUser.loginId)}</code></td>
        <td><span class="status role-${managedUser.role.toLowerCase()}">${escapeHtml(roleLabel(managedUser.role))}</span></td>
        <td>${escapeHtml(managedUser.groupName ?? "—")}</td>
        <td>${escapeHtml(managedUser.breakTypeName ?? "—")}</td>
        <td>${escapeHtml(managedUser.workTimeTypeName ?? "—")}</td>
        <td>${escapeHtml(managerGroups)}</td>
        <td class="temporal">${escapeHtml(formatJapanTimestamp(managedUser.createdAt, false))}</td>
      </tr>
    `;
  }).join("");
}

function userListMarkup(users: ManagedUser[], masters: MasterData): string {
  return `
    <section class="panel user-list-panel" aria-labelledby="user-list-heading">
      <div class="panel-heading-row">
        <h2 class="panel-title" id="user-list-heading">利用者一覧 <span class="count">${users.length}件</span></h2>
      </div>
      <div class="table-scroll">
        <table class="user-table">
          <thead>
            <tr>
              <th>社員ID</th>
              <th>利用者名</th>
              <th>ログインID</th>
              <th>ロール</th>
              <th>所属グループ</th>
              <th>休憩区分</th>
              <th>勤務区分</th>
              <th>上長の閲覧対象</th>
              <th class="temporal">登録日時</th>
            </tr>
          </thead>
          <tbody>${userRows(users, masters)}</tbody>
        </table>
      </div>
    </section>
  `;
}

function createFormMarkup(masters: MasterData): string {
  const groupOptions = masters.groups.map((group) =>
    `<option value="${escapeHtml(group.id)}">${escapeHtml(group.name)}</option>`
  ).join("");
  const managerGroups = masters.groups.length > 0
    ? `
      <div class="manager-group-options" id="manager-group-options">
        ${masters.groups.map((group) => `
          <label class="checkbox-label">
            <input type="checkbox" name="managerGroupIds" value="${escapeHtml(group.id)}" />
            <span><strong>${escapeHtml(group.name)}</strong><small>${escapeHtml(group.id)}</small></span>
          </label>
        `).join("")}
      </div>
    `
    : `
      <div class="notice" id="manager-group-options">
        現在、選択できるグループがありません。必要な上長を登録する前に、社員と所属グループを登録してください。
      </div>
    `;
  return `
    <section class="panel user-create-panel" aria-labelledby="user-create-heading">
      <h2 class="panel-title" id="user-create-heading">利用者登録</h2>
      <form class="user-create-form" id="user-create-form" novalidate>
        <div class="alert error form-message" id="user-form-message" role="alert" hidden></div>
        <p class="input-guidance">
          初期パスワードは12文字以上、UTF-8で72バイト以内です。登録後は一覧にパスワードを表示しません。
        </p>
        <div class="form-grid user-form-grid">
          <div class="field">
            <label for="user-employee-id">社員ID <span class="required">必須</span></label>
            <input id="user-employee-id" name="employeeId" maxlength="20" autocomplete="off" aria-describedby="user-employee-id-error" />
            ${fieldErrorMarkup("user-employee-id")}
          </div>
          <div class="field">
            <label for="user-login-id">ログインID <span class="required">必須</span></label>
            <input id="user-login-id" name="loginId" maxlength="80" autocomplete="off" aria-describedby="user-login-id-error" />
            ${fieldErrorMarkup("user-login-id")}
          </div>
          <div class="field">
            <label for="user-name">利用者名 <span class="required">必須</span></label>
            <input id="user-name" name="userName" maxlength="120" autocomplete="off" aria-describedby="user-name-error" />
            ${fieldErrorMarkup("user-name")}
          </div>
          <div class="field">
            <label for="user-role">ロール <span class="required">必須</span></label>
            <select id="user-role" name="role" aria-describedby="user-role-error">
              <option value="EMPLOYEE" selected>社員</option>
              <option value="MANAGER">上長</option>
              <option value="ADMIN">管理者</option>
            </select>
            ${fieldErrorMarkup("user-role")}
          </div>
          <div class="field">
            <label for="initial-password">初期パスワード <span class="required">必須</span></label>
            <input id="initial-password" name="password" type="password" minlength="12" autocomplete="new-password" aria-describedby="initial-password-error" />
            ${fieldErrorMarkup("initial-password")}
          </div>
          <div class="field">
            <label for="confirm-password">初期パスワード（確認） <span class="required">必須</span></label>
            <input id="confirm-password" name="passwordConfirmation" type="password" minlength="12" autocomplete="new-password" aria-describedby="confirm-password-error" />
            ${fieldErrorMarkup("confirm-password")}
          </div>
        </div>

        <section class="user-role-fields" id="employee-role-fields" aria-labelledby="employee-role-heading">
          <h3 id="employee-role-heading">社員設定</h3>
          <div class="form-grid user-form-grid">
            <div class="field">
              <label for="user-group-id">所属グループID <span class="required">必須</span></label>
              <input id="user-group-id" name="groupId" maxlength="20" list="known-groups" autocomplete="off" aria-describedby="user-group-id-error" />
              <datalist id="known-groups">${groupOptions}</datalist>
              ${fieldErrorMarkup("user-group-id")}
            </div>
            <div class="field">
              <label for="user-group-name">所属グループ名 <span class="required">必須</span></label>
              <input id="user-group-name" name="groupName" maxlength="120" autocomplete="off" aria-describedby="user-group-name-error" />
              ${fieldErrorMarkup("user-group-name")}
            </div>
            <div class="field">
              <label for="user-break-type">休憩区分 <span class="required">必須</span></label>
              <select id="user-break-type" name="breakTypeId" aria-describedby="user-break-type-error">
                ${optionsMarkup(
                  masters.breakTypes
                    .filter((type) => type.enabled)
                    .map((type) => ({ value: type.id, label: type.name })),
                  "",
                  "選択してください",
                )}
              </select>
              ${fieldErrorMarkup("user-break-type")}
            </div>
            <div class="field">
              <label for="user-work-time-type">勤務区分 <span class="required">必須</span></label>
              <select id="user-work-time-type" name="workTimeTypeId" aria-describedby="user-work-time-type-error">
                ${optionsMarkup(
                  masters.workTimeTypes
                    .filter((type) => type.enabled)
                    .map((type) => ({ value: type.id, label: type.name })),
                  "",
                  "選択してください",
                )}
              </select>
              ${fieldErrorMarkup("user-work-time-type")}
            </div>
          </div>
        </section>

        <section class="user-role-fields" id="manager-role-fields" aria-labelledby="manager-role-heading" hidden>
          <h3 id="manager-role-heading">閲覧対象グループ</h3>
          <p class="input-guidance">上長が日報を参照できるグループを選択します。未選択の場合、この上長は日報を参照できません。</p>
          ${managerGroups}
          ${fieldErrorMarkup("manager-group-ids")}
        </section>

        <div class="form-actions">
          <button class="button secondary" id="reset-user-form" type="reset">クリア</button>
          <button class="button primary" id="create-user-button" type="submit">登録する</button>
        </div>
      </form>
    </section>
  `;
}

function renderContent(
  root: HTMLElement,
  user: User,
  masters: MasterData,
  users: ManagedUser[],
  callbacks: UserManagementCallbacks,
  successMessage = "",
): void {
  document.title = "利用者管理 | 日報管理システム";
  root.innerHTML = appShell({
    user,
    title: "利用者管理",
    description: "管理者のみ、利用者の参照と新規登録を行えます。",
    active: "users",
    screenId: "S-006",
    content: `
      ${successMessage ? `<div class="alert success user-form-success" role="status">${escapeHtml(successMessage)}</div>` : ""}
      ${createFormMarkup(masters)}
      ${userListMarkup(users, masters)}
    `,
  });
  requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
    "click",
    callbacks.onLogout,
  );

  const form = requiredElement<HTMLFormElement>(root, "#user-create-form");
  const submit = requiredElement<HTMLButtonElement>(
    root,
    "#create-user-button",
  );
  const formMessage = requiredElement<HTMLElement>(root, "#user-form-message");
  const role = requiredElement<HTMLSelectElement>(root, "#user-role");

  const fieldByName = {
    employeeId: requiredElement<HTMLInputElement>(root, "#user-employee-id"),
    loginId: requiredElement<HTMLInputElement>(root, "#user-login-id"),
    userName: requiredElement<HTMLInputElement>(root, "#user-name"),
    role,
    password: requiredElement<HTMLInputElement>(root, "#initial-password"),
    passwordConfirmation: requiredElement<HTMLInputElement>(
      root,
      "#confirm-password",
    ),
    groupId: requiredElement<HTMLInputElement>(root, "#user-group-id"),
    groupName: requiredElement<HTMLInputElement>(root, "#user-group-name"),
    breakTypeId: requiredElement<HTMLSelectElement>(
      root,
      "#user-break-type",
    ),
    workTimeTypeId: requiredElement<HTMLSelectElement>(
      root,
      "#user-work-time-type",
    ),
  };

  const clearFieldError = (fieldName: keyof typeof fieldByName): void => {
    fieldByName[fieldName].removeAttribute("aria-invalid");
    const error = requiredElement<HTMLElement>(
      root,
      `#${fieldByName[fieldName].id}-error`,
    );
    error.hidden = true;
    error.textContent = "";
  };

  const showFieldError = (
    fieldName: keyof typeof fieldByName,
    message: string,
  ): void => {
    fieldByName[fieldName].setAttribute("aria-invalid", "true");
    const error = requiredElement<HTMLElement>(
      root,
      `#${fieldByName[fieldName].id}-error`,
    );
    error.textContent = message;
    error.hidden = false;
  };

  const clearManagerGroupError = (): void => {
    const error = requiredElement<HTMLElement>(
      root,
      "#manager-group-ids-error",
    );
    error.hidden = true;
    error.textContent = "";
  };

  const updateRoleFields = (): void => {
    const selectedRole = role.value as UserRole;
    requiredElement<HTMLElement>(root, "#employee-role-fields").hidden =
      selectedRole !== "EMPLOYEE";
    requiredElement<HTMLElement>(root, "#manager-role-fields").hidden =
      selectedRole !== "MANAGER";
  };

  for (const [fieldName, field] of Object.entries(fieldByName)) {
    field.addEventListener("input", () => {
      clearFieldError(fieldName as keyof typeof fieldByName);
      formMessage.hidden = true;
    });
  }
  role.addEventListener("change", () => {
    updateRoleFields();
    clearFieldError("role");
  });
  const syncKnownGroupName = (): void => {
    const group = masters.groups.find(
      (candidate) => candidate.id === fieldByName.groupId.value,
    );
    if (group) {
      fieldByName.groupName.value = group.name;
      fieldByName.groupName.readOnly = true;
      clearFieldError("groupName");
      return;
    }
    if (fieldByName.groupName.readOnly) {
      fieldByName.groupName.value = "";
    }
    fieldByName.groupName.readOnly = false;
  };
  fieldByName.groupId.addEventListener("input", syncKnownGroupName);
  fieldByName.groupId.addEventListener("change", syncKnownGroupName);
  root.querySelectorAll<HTMLInputElement>(
    'input[name="managerGroupIds"]',
  ).forEach((checkbox) => {
    checkbox.addEventListener("change", clearManagerGroupError);
  });
  form.addEventListener("reset", () => {
    window.setTimeout(() => {
      updateRoleFields();
      formMessage.hidden = true;
      for (const fieldName of Object.keys(fieldByName)) {
        clearFieldError(fieldName as keyof typeof fieldByName);
      }
      clearManagerGroupError();
      syncKnownGroupName();
    });
  });

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    for (const fieldName of Object.keys(fieldByName)) {
      clearFieldError(fieldName as keyof typeof fieldByName);
    }
    clearManagerGroupError();
    formMessage.hidden = true;

    const selectedRole = role.value as UserRole;
    const employeeId = fieldByName.employeeId.value.trim();
    const loginId = fieldByName.loginId.value.trim();
    const userName = fieldByName.userName.value.trim();
    const password = fieldByName.password.value;
    const confirmation = fieldByName.passwordConfirmation.value;
    const identifierPattern = /^[A-Za-z0-9_.-]+$/;
    let valid = true;
    const fail = (
      fieldName: keyof typeof fieldByName,
      message: string,
    ): void => {
      showFieldError(fieldName, message);
      valid = false;
    };

    if (!employeeId) fail("employeeId", "社員IDを入力してください。");
    else if (!identifierPattern.test(employeeId)) {
      fail("employeeId", "社員IDが不正です。");
    }
    if (!loginId) fail("loginId", "ログインIDを入力してください。");
    else if (!identifierPattern.test(loginId)) {
      fail("loginId", "ログインIDが不正です。");
    }
    if (!userName) fail("userName", "利用者名を入力してください。");
    if (!password) fail("password", "初期パスワードを入力してください。");
    else if (Array.from(password).length < 12) {
      fail("password", "初期パスワードは12文字以上で入力してください。");
    } else if (new TextEncoder().encode(password).length > 72) {
      fail("password", "初期パスワードはUTF-8で72バイト以内にしてください。");
    }
    if (!confirmation) {
      fail("passwordConfirmation", "確認用パスワードを入力してください。");
    } else if (confirmation !== password) {
      fail("passwordConfirmation", "初期パスワードと一致しません。");
    }
    if (selectedRole === "EMPLOYEE") {
      if (!fieldByName.groupId.value.trim()) {
        fail("groupId", "グループIDを入力してください。");
      }
      if (!fieldByName.groupName.value.trim()) {
        fail("groupName", "グループ名を入力してください。");
      }
      if (!fieldByName.breakTypeId.value) {
        fail("breakTypeId", "休憩区分を選択してください。");
      }
      if (!fieldByName.workTimeTypeId.value) {
        fail("workTimeTypeId", "勤務区分を選択してください。");
      }
    }
    if (!valid) {
      form.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
      return;
    }

    const input: CreateManagedUserInput = {
      employeeId,
      loginId,
      userName,
      role: selectedRole,
      password,
      groupId: selectedRole === "EMPLOYEE"
        ? fieldByName.groupId.value.trim()
        : null,
      groupName: selectedRole === "EMPLOYEE"
        ? fieldByName.groupName.value.trim()
        : null,
      breakTypeId: selectedRole === "EMPLOYEE"
        ? fieldByName.breakTypeId.value
        : null,
      workTimeTypeId: selectedRole === "EMPLOYEE"
        ? fieldByName.workTimeTypeId.value
        : null,
      managerGroupIds: selectedRole === "MANAGER"
        ? Array.from(form.querySelectorAll<HTMLInputElement>(
            'input[name="managerGroupIds"]:checked',
          )).map((checkbox) => checkbox.value)
        : [],
    };

    submit.disabled = true;
    submit.textContent = "登録中...";
    try {
      const created = await createManagedUser(input);
      if (!callbacks.isActive()) return;
      if (
        created.groupId
        && created.groupName
      ) {
        const existingGroup = masters.groups.find(
          (group) => group.id === created.groupId,
        );
        if (existingGroup) {
          existingGroup.name = created.groupName;
        } else {
          masters.groups.push({
            id: created.groupId,
            name: created.groupName,
          });
        }
        masters.groups.sort((left, right) =>
          left.id.localeCompare(right.id, "ja")
        );
      }
      if (
        created.role === "EMPLOYEE"
        && created.groupId
        && created.groupName
      ) {
        masters.employees.push({
          userId: created.userId,
          employeeId: created.employeeId,
          name: created.userName,
          groupId: created.groupId,
          groupName: created.groupName,
        });
        masters.employees.sort((left, right) =>
          left.employeeId.localeCompare(right.employeeId, "ja")
        );
      }
      renderContent(
        root,
        user,
        masters,
        sortedUsers([...users, created]),
        callbacks,
        `${created.userName}を登録しました。`,
      );
      requiredElement<HTMLElement>(root, "#page-title").focus();
    } catch (error) {
      submit.disabled = false;
      submit.textContent = "登録する";
      if (error instanceof ApiError) {
        formMessage.textContent = error.message;
        formMessage.hidden = false;
        for (const [field, message] of Object.entries(error.fieldErrors)) {
          if (field === "managerGroupIds") {
            const managerError = requiredElement<HTMLElement>(
              root,
              "#manager-group-ids-error",
            );
            managerError.textContent = message;
            managerError.hidden = false;
          } else if (field in fieldByName) {
            showFieldError(field as keyof typeof fieldByName, message);
          }
        }
      } else {
        formMessage.textContent =
          "利用者を登録できませんでした。通信状態を確認して再度お試しください。";
        formMessage.hidden = false;
      }
    }
  });

  updateRoleFields();
  syncKnownGroupName();
}

export async function renderUserManagement(
  root: HTMLElement,
  user: User,
  masters: MasterData,
  callbacks: UserManagementCallbacks,
): Promise<void> {
  root.innerHTML = loadingShell(
    user,
    "利用者管理",
    "users",
    "S-006",
  );
  requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
    "click",
    callbacks.onLogout,
  );
  try {
    const users = await loadManagedUsers();
    if (!callbacks.isActive()) return;
    renderContent(root, user, masters, users, callbacks);
  } catch (error) {
    if (!callbacks.isActive()) return;
    root.innerHTML = appShell({
      user,
      title: "利用者管理",
      active: "users",
      screenId: "S-006",
      content: errorPanel(
        error instanceof Error
          ? error.message
          : "利用者一覧を取得できませんでした。",
      ),
    });
    requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
      "click",
      callbacks.onLogout,
    );
    root.querySelector("#retry-button")?.addEventListener("click", () => {
      void renderUserManagement(root, user, masters, callbacks);
    });
  }
}
