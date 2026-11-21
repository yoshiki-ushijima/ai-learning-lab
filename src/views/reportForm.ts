import { ApiError, createReport, loadReport, updateReport } from "../api";
import { escapeHtml, optionsMarkup, requiredElement, setText } from "../dom";
import {
  formatJapanTimestamp,
  formatMinutes,
  parseDuration,
} from "../format";
import { calculateTimeBreakdown } from "../time";
import type {
  HolidayTypeCode,
  MasterData,
  ReportDetail,
  ReportInput,
  User,
} from "../types";
import { appShell, errorPanel, loadingShell } from "./shell";

export interface ReportFormCallbacks {
  isActive: () => boolean;
  onLogout: () => void;
  onSaved: () => void;
  onRetry: () => void;
}

interface DraftWorkItem {
  projectId: string;
  workCategoryId: string;
  duration: string;
}

function initialInputDate(query: string): string {
  const params = new URLSearchParams(query);
  const value = params.get("date") ?? "";
  return /^\d{4}-\d{2}-\d{2}$/.test(value) ? value : "";
}

function workItemRows(
  items: DraftWorkItem[],
  masters: MasterData,
): string {
  return items
    .map(
      (item, index) => `
        <tr data-item-index="${index}">
          <td>
            <label class="visually-hidden" for="project-${index}">案件 ${index + 1}</label>
            <select id="project-${index}" data-field="projectId" data-index="${index}">
              ${optionsMarkup(
                masters.projects.map((project) => ({
                  value: project.id,
                  label: project.name,
                })),
                item.projectId,
                "選択してください",
              )}
            </select>
          </td>
          <td>
            <label class="visually-hidden" for="category-${index}">作業分類 ${index + 1}</label>
            <select id="category-${index}" data-field="workCategoryId" data-index="${index}">
              ${optionsMarkup(
                masters.workCategories.map((category) => ({
                  value: category.id,
                  label: category.name,
                })),
                item.workCategoryId,
                "選択してください",
              )}
            </select>
          </td>
          <td>
            <label class="visually-hidden" for="duration-${index}">作業時間 ${index + 1}</label>
            <input class="number-input" id="duration-${index}" data-field="duration" data-index="${index}" inputmode="numeric" value="${escapeHtml(item.duration)}" placeholder="8:00" />
          </td>
          <td class="action-cell">
            <button class="button danger-secondary compact" data-remove-item="${index}" type="button"${items.length === 1 ? " disabled" : ""} aria-label="明細 ${index + 1} を削除">削除</button>
          </td>
        </tr>
      `,
    )
    .join("");
}

function fieldErrorMarkup(id: string): string {
  return `<p class="field-error" id="${id}-error" hidden></p>`;
}

function formMarkup(
  user: User,
  masters: MasterData,
  report: ReportDetail | null,
  date: string,
): string {
  const holidayType = report?.holidayType ?? "WORKDAY";
  const holidayWork = report
    ? Boolean(report.startTime || report.workItems.length)
    : true;
  const currentBreak = masters.breakTypes.find(
    (type) => type.id === user.breakTypeId,
  );
  const currentWorkTime = masters.workTimeTypes.find(
    (type) => type.id === user.workTimeTypeId,
  );
  const savedInfo = report
    ? `
      <section class="panel" aria-labelledby="saved-info-heading">
        <h2 class="panel-title" id="saved-info-heading">保存済みの日報情報</h2>
        <dl class="info-grid compact-grid">
          <div class="info-item"><dt>社員名</dt><dd>${escapeHtml(report.employeeName)}</dd></div>
          <div class="info-item"><dt>所属グループ</dt><dd>${escapeHtml(report.groupName)}</dd></div>
          <div class="info-item"><dt>現在の状態</dt><dd>${escapeHtml(report.approvalStatus === "REJECTED" ? "差戻し" : "下書き")}</dd></div>
          <div class="info-item"><dt>休日区分</dt><dd>${escapeHtml(report.holidayTypeName)}</dd></div>
          <div class="info-item"><dt>休憩区分</dt><dd>${escapeHtml(report.breakTypeName ?? "—")}</dd></div>
          <div class="info-item"><dt>勤務区分</dt><dd>${escapeHtml(report.workTimeTypeName ?? "—")}</dd></div>
          <div class="info-item number"><dt>保存済み実勤務</dt><dd>${escapeHtml(formatMinutes(report.workMinutes))}</dd></div>
          <div class="info-item number"><dt>保存済み作業時間</dt><dd>${escapeHtml(formatMinutes(report.totalWorkItemMinutes))}</dd></div>
        </dl>
      </section>
    `
    : `
      <section class="panel" aria-labelledby="employee-info-heading">
        <h2 class="panel-title" id="employee-info-heading">社員情報</h2>
        <dl class="info-grid compact-grid">
          <div class="info-item"><dt>社員名</dt><dd>${escapeHtml(user.userName)}</dd></div>
          <div class="info-item"><dt>所属グループ</dt><dd>${escapeHtml(user.groupName ?? "—")}</dd></div>
          <div class="info-item"><dt>休憩区分</dt><dd>${escapeHtml(currentBreak?.name ?? "—")}</dd></div>
          <div class="info-item"><dt>勤務区分</dt><dd>${escapeHtml(currentWorkTime?.name ?? "—")}</dd></div>
        </dl>
      </section>
    `;

  const rejection = report?.approvalStatus === "REJECTED"
    ? `
      <section class="alert error rejection-alert">
        <strong>差戻し</strong>
        <div>${escapeHtml(report.rejectorName ?? "—")} · ${escapeHtml(formatJapanTimestamp(report.rejectedAt))}</div>
        <div class="preserve-lines">${escapeHtml(report.rejectComment ?? "—")}</div>
      </section>
    `
    : "";

  return `
    <form class="report-form" id="report-form" novalidate>
      <div class="alert error form-message" id="form-message" role="alert" hidden></div>
      ${rejection}
      ${savedInfo}

      <section class="panel" aria-labelledby="report-header-heading">
        <h2 class="panel-title" id="report-header-heading">日報ヘッダ</h2>
        <div class="form-grid">
          <div class="field">
            <label for="report-date">日付 <span class="required">必須</span></label>
            <input id="report-date" name="reportDate" type="date" value="${escapeHtml(report?.reportDate ?? date)}" aria-describedby="report-date-error" />
            ${fieldErrorMarkup("report-date")}
          </div>
          <div class="field">
            <label for="report-holiday-type">休日区分 <span class="required">必須</span></label>
            <select id="report-holiday-type" name="holidayType" aria-describedby="report-holiday-type-error">
              ${optionsMarkup(
                masters.holidayTypes
                  .filter((type) => type.enabled || type.code === report?.holidayType)
                  .map((type) => ({ value: type.code, label: type.name })),
                holidayType,
              )}
            </select>
            ${fieldErrorMarkup("report-holiday-type")}
          </div>
          <div class="field" id="holiday-work-field"${holidayType === "HOLIDAY" ? "" : " hidden"}>
            <label>休日出勤</label>
            <label class="checkbox-label">
              <input id="holiday-work" name="holidayWork" type="checkbox"${holidayWork ? " checked" : ""} />
              作業あり
            </label>
          </div>
          <div class="field">
            <label for="start-time">勤務開始時刻</label>
            <input id="start-time" name="startTime" type="time" value="${escapeHtml(report?.startTime ?? "")}" aria-describedby="start-time-error" />
            ${fieldErrorMarkup("start-time")}
          </div>
          <div class="field">
            <label for="end-time">勤務終了時刻</label>
            <input id="end-time" name="endTime" type="time" value="${escapeHtml(report?.endTime ?? "")}" aria-describedby="end-time-error" />
            ${fieldErrorMarkup("end-time")}
          </div>
          <div class="field wide">
            <label for="remarks">備考</label>
            <textarea id="remarks" name="remarks" rows="4" maxlength="1000" aria-describedby="remarks-error">${escapeHtml(report?.remarks ?? "")}</textarea>
            ${fieldErrorMarkup("remarks")}
          </div>
        </div>
      </section>

      ${report ? `
        <section class="panel current-settings-panel" aria-labelledby="current-settings-heading">
          <h2 class="panel-title" id="current-settings-heading">保存時に使用する現在設定</h2>
          <dl class="info-grid compact-grid">
            <div class="info-item"><dt>休憩区分</dt><dd>${escapeHtml(currentBreak?.name ?? "—")}</dd></div>
            <div class="info-item"><dt>休憩時間帯</dt><dd>${escapeHtml(currentBreak?.periods.map((period) => `${formatTimeRange(period.startMinutes, period.endMinutes)}`).join("、") || "—")}</dd></div>
            <div class="info-item"><dt>勤務区分</dt><dd>${escapeHtml(currentWorkTime?.name ?? "—")}</dd></div>
            <div class="info-item"><dt>通常勤務帯</dt><dd>${escapeHtml(currentWorkTime ? formatTimeRange(currentWorkTime.regularStartMinutes, currentWorkTime.regularEndMinutes) : "—")}</dd></div>
            <div class="info-item"><dt>深夜勤務帯</dt><dd>${escapeHtml(currentWorkTime ? formatTimeRange(currentWorkTime.nightStartMinutes, currentWorkTime.nightEndMinutes) : "—")}</dd></div>
          </dl>
        </section>
      ` : ""}

      <section class="panel calculation-panel" aria-labelledby="calculation-heading">
        <h2 class="panel-title" id="calculation-heading">勤務時間の計算結果</h2>
        <dl class="info-grid calculation-grid">
          <div class="info-item number"><dt>自動休憩</dt><dd id="break-minutes">0:00</dd></div>
          <div class="info-item number"><dt>実勤務</dt><dd id="work-minutes">0:00</dd></div>
          <div class="info-item number"><dt>通常勤務</dt><dd id="regular-minutes">0:00</dd></div>
          <div class="info-item number"><dt>残業</dt><dd id="overtime-minutes">0:00</dd></div>
          <div class="info-item number"><dt>深夜</dt><dd id="night-minutes">0:00</dd></div>
          <div class="info-item number"><dt>作業時間合計</dt><dd id="item-total">0:00</dd></div>
        </dl>
      </section>

      <section class="panel work-items-panel" id="work-items-panel" aria-labelledby="work-items-heading">
        <div class="panel-heading-row">
          <h2 class="panel-title" id="work-items-heading">作業明細</h2>
          <button class="button secondary" id="add-work-item" type="button">明細を追加</button>
        </div>
        <p class="input-guidance">作業時間はH:mm形式、または130→1:30、800→8:00のように数字だけでも入力できます。</p>
        <div class="table-scroll">
          <table class="work-items-table">
            <thead><tr><th>案件</th><th>作業分類</th><th class="number">作業時間</th><th>操作</th></tr></thead>
            <tbody id="work-item-rows"></tbody>
          </table>
        </div>
        ${fieldErrorMarkup("work-items")}
      </section>

      <div class="form-actions">
        <a class="button secondary" href="#/reports">一覧へ戻る</a>
        <button class="button primary" id="save-button" type="submit">保存</button>
      </div>
    </form>
  `;
}

function formatTimeRange(start: number, end: number): string {
  const format = (minutes: number) =>
    `${String(Math.floor(minutes / 60)).padStart(2, "0")}:${String(minutes % 60).padStart(2, "0")}`;
  return `${format(start)}〜${format(end)}`;
}

export async function renderReportForm(
  root: HTMLElement,
  user: User,
  masters: MasterData,
  reportId: string | null,
  dateQuery: string,
  callbacks: ReportFormCallbacks,
): Promise<void> {
  const render = ++reportFormRender;
  const isEdit = reportId !== null;
  const title = isEdit ? "日報編集" : "日報登録";
  document.title = `${title} | 日報管理システム`;
  root.innerHTML = loadingShell(user, title);

  let report: ReportDetail | null = null;
  let loadError: unknown = null;
  if (reportId) {
    try {
      report = await loadReport(reportId);
      if (
        report.employeeUserId !== user.userId ||
        (report.approvalStatus !== "DRAFT" &&
          report.approvalStatus !== "REJECTED")
      ) {
        throw new Error("この日報を編集する権限がありません。");
      }
    } catch (error) {
      loadError = error;
    }
  }
  if (!callbacks.isActive() || render !== reportFormRender) {
    return;
  }

  if (loadError || (isEdit && !report)) {
    root.innerHTML = appShell({
      user,
      title,
      actions: '<a class="button secondary" href="#/reports">一覧へ戻る</a>',
      content: errorPanel(
        loadError instanceof Error ? loadError.message : "日報を取得できませんでした。",
      ),
    });
    requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
      "click",
      callbacks.onLogout,
    );
    root.querySelector("#retry-button")?.addEventListener("click", callbacks.onRetry);
    return;
  }

  root.innerHTML = appShell({
    user,
    title,
    description: isEdit
      ? "本人の下書き・差戻しの日報を修正します。"
      : "勤務実績と作業明細を入力し、下書きとして保存します。",
    actions: '<a class="button secondary" href="#/reports">一覧へ戻る</a>',
    content: formMarkup(user, masters, report, initialInputDate(dateQuery)),
  });

  const form = requiredElement<HTMLFormElement>(root, "#report-form");
  const holidaySelect = requiredElement<HTMLSelectElement>(
    root,
    "#report-holiday-type",
  );
  const holidayWork = requiredElement<HTMLInputElement>(root, "#holiday-work");
  const holidayWorkField = requiredElement<HTMLElement>(
    root,
    "#holiday-work-field",
  );
  const startTime = requiredElement<HTMLInputElement>(root, "#start-time");
  const endTime = requiredElement<HTMLInputElement>(root, "#end-time");
  const itemRows = requiredElement<HTMLTableSectionElement>(
    root,
    "#work-item-rows",
  );
  const workItemsPanel = requiredElement<HTMLElement>(
    root,
    "#work-items-panel",
  );
  const addItemButton = requiredElement<HTMLButtonElement>(
    root,
    "#add-work-item",
  );
  const saveButton = requiredElement<HTMLButtonElement>(root, "#save-button");
  const formMessage = requiredElement<HTMLElement>(root, "#form-message");
  const breakType = masters.breakTypes.find(
    (type) => type.id === user.breakTypeId,
  );
  const workTimeType = masters.workTimeTypes.find(
    (type) => type.id === user.workTimeTypeId,
  );
  let items: DraftWorkItem[] =
    report?.workItems.map((item) => ({
      projectId: item.projectId,
      workCategoryId: item.workCategoryId,
      duration: formatMinutes(item.workMinutes),
    })) ?? [
      {
        projectId: "",
        workCategoryId: "",
        duration: "",
      },
    ];

  function workingEnabled(): boolean {
    const code = holidaySelect.value as HolidayTypeCode;
    if (code === "PAID_LEAVE") return false;
    if (code === "HOLIDAY") return holidayWork.checked;
    return true;
  }

  function clearErrors(): void {
    formMessage.hidden = true;
    formMessage.textContent = "";
    for (const error of root.querySelectorAll<HTMLElement>(".field-error")) {
      error.hidden = true;
      error.textContent = "";
    }
    for (const input of root.querySelectorAll<HTMLElement>("[aria-invalid]")) {
      input.removeAttribute("aria-invalid");
    }
  }

  function calculate(): void {
    const enabled = workingEnabled();
    startTime.disabled = !enabled;
    endTime.disabled = !enabled;
    workItemsPanel.hidden = !enabled;

    const breakdown =
      enabled && breakType && workTimeType
        ? calculateTimeBreakdown(
            startTime.value,
            endTime.value,
            breakType.periods,
            workTimeType,
          )
        : null;
    const values: Record<string, number> = {
      "break-minutes": breakdown?.breakMinutes ?? 0,
      "work-minutes": breakdown?.workMinutes ?? 0,
      "regular-minutes": breakdown?.regularWorkMinutes ?? 0,
      "overtime-minutes": breakdown?.overtimeWorkMinutes ?? 0,
      "night-minutes": breakdown?.nightWorkMinutes ?? 0,
      "item-total": items.reduce(
        (sum, item) => sum + (parseDuration(item.duration) ?? 0),
        0,
      ),
    };
    for (const [id, value] of Object.entries(values)) {
      setText(root, `#${id}`, formatMinutes(enabled ? value : 0));
    }
  }

  function renderItems(): void {
    itemRows.innerHTML = workItemRows(items, masters);
    for (const control of itemRows.querySelectorAll<
      HTMLInputElement | HTMLSelectElement
    >("[data-field]")) {
      const index = Number(control.dataset.index);
      const field = control.dataset.field as keyof DraftWorkItem;
      control.addEventListener("input", () => {
        const item = items[index];
        if (item) item[field] = control.value;
        clearErrors();
        calculate();
      });
      if (control instanceof HTMLInputElement && field === "duration") {
        control.addEventListener("blur", () => {
          const item = items[index];
          if (!item) return;
          const parsed = parseDuration(item.duration);
          if (parsed !== null) {
            item.duration = formatMinutes(parsed);
            control.value = item.duration;
            calculate();
          }
        });
      }
    }
    for (const button of itemRows.querySelectorAll<HTMLButtonElement>(
      "[data-remove-item]",
    )) {
      button.addEventListener("click", () => {
        const index = Number(button.dataset.removeItem);
        items = items.filter((_, itemIndex) => itemIndex !== index);
        renderItems();
        calculate();
      });
    }
  }

  function updateHolidayControls(): void {
    const holiday = holidaySelect.value as HolidayTypeCode;
    holidayWorkField.hidden = holiday !== "HOLIDAY";
    if (holiday !== "HOLIDAY") {
      holidayWork.checked = holiday !== "PAID_LEAVE";
    }
    calculate();
  }

  function inputValue(id: string): string {
    return requiredElement<HTMLInputElement | HTMLTextAreaElement>(root, id)
      .value;
  }

  function showApiErrors(error: ApiError): void {
    formMessage.textContent = error.message;
    formMessage.hidden = false;
    for (const [field, message] of Object.entries(error.fieldErrors)) {
      const ids: Record<string, string> = {
        reportDate: "#report-date-error",
        holidayType: "#report-holiday-type-error",
        startTime: "#start-time-error",
        endTime: "#end-time-error",
        remarks: "#remarks-error",
        workItems: "#work-items-error",
      };
      const errorId = ids[field];
      if (errorId) {
        const element = root.querySelector<HTMLElement>(errorId);
        if (element) {
          element.textContent = message;
          element.hidden = false;
        }
      }
    }
  }

  requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
    "click",
    callbacks.onLogout,
  );
  holidaySelect.addEventListener("change", () => {
    clearErrors();
    updateHolidayControls();
  });
  holidayWork.addEventListener("change", () => {
    clearErrors();
    calculate();
  });
  startTime.addEventListener("input", () => {
    clearErrors();
    calculate();
  });
  endTime.addEventListener("input", () => {
    clearErrors();
    calculate();
  });
  form.addEventListener("input", clearErrors);
  addItemButton.addEventListener("click", () => {
    items.push({ projectId: "", workCategoryId: "", duration: "" });
    renderItems();
    calculate();
  });
  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearErrors();
    const enabled = workingEnabled();
    const invalidDuration = items.find(
      (item) => enabled && parseDuration(item.duration) === null,
    );
    if (invalidDuration) {
      const element = root.querySelector<HTMLElement>("#work-items-error");
      if (element) {
        element.textContent =
          "作業時間はH:mm形式、または分が00〜59の数字で入力してください。";
        element.hidden = false;
      }
      return;
    }

    const input: ReportInput = {
      reportDate: inputValue("#report-date"),
      holidayType: holidaySelect.value as HolidayTypeCode,
      startTime: enabled ? startTime.value || null : null,
      endTime: enabled ? endTime.value || null : null,
      remarks: inputValue("#remarks") || null,
      workItems: enabled
        ? items.map((item) => ({
            projectId: item.projectId,
            workCategoryId: item.workCategoryId,
            workMinutes: parseDuration(item.duration) ?? 0,
          }))
        : [],
    };
    saveButton.disabled = true;
    saveButton.textContent = "保存中...";

    try {
      if (reportId) await updateReport(reportId, input);
      else await createReport(input);
      if (!callbacks.isActive()) return;
      callbacks.onSaved();
    } catch (error) {
      if (!callbacks.isActive()) return;
      saveButton.disabled = false;
      saveButton.textContent = "保存";
      if (error instanceof ApiError) {
        showApiErrors(error);
      } else {
        formMessage.textContent =
          "保存が完了したか確認できません。入力を残しています。再送する前に一覧で対象日報をご確認ください。";
        formMessage.hidden = false;
      }
    }
  });

  renderItems();
  updateHolidayControls();
}

let reportFormRender = 0;
