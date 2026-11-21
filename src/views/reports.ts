import { searchReports } from "../api";
import { escapeHtml, optionsMarkup, requiredElement } from "../dom";
import {
  calendarDays,
  formatApprovedAt,
  formatDate,
  formatMinutes,
  formatSubmittedAt,
  statusLabel,
} from "../format";
import type {
  MasterData,
  ReportSearchCriteria,
  ReportSummary,
  User,
} from "../types";
import { appShell, errorPanel, loadingShell } from "./shell";

export interface ReportListCallbacks {
  isActive: () => boolean;
  onLogout: () => void;
}

let reportListRender = 0;
let selectedCalendarMonth: string | null = null;
let pendingListPosition:
  | {
      scrollX: number;
      scrollY: number;
      listScrollLeft: number;
      calendarScrollLeft: number;
    }
  | null = null;

export function resetReportListState(): void {
  selectedCalendarMonth = null;
  pendingListPosition = null;
}

function monthShift(month: string, offset: number): string {
  const [yearText, monthText] = month.split("-");
  const date = new Date(Number(yearText), Number(monthText) - 1 + offset, 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`;
}

function hasSearchFilters(criteria: ReportSearchCriteria, user: User): boolean {
  return Boolean(
    criteria.from ||
      criteria.to ||
      criteria.approvalStatus ||
      criteria.holidayType ||
      (user.role !== "EMPLOYEE" && (criteria.employeeId || criteria.groupId)),
  );
}

function calendarMarkup(
  criteria: ReportSearchCriteria,
  reports: ReportSummary[],
  user: User,
): string {
  const reportsByDate = new Map<string, ReportSummary[]>();
  for (const report of reports) {
    const values = reportsByDate.get(report.reportDate) ?? [];
    values.push(report);
    reportsByDate.set(report.reportDate, values);
  }

  const allowNew = user.role === "EMPLOYEE" && !hasSearchFilters(criteria, user);
  const weekdays = ["日", "月", "火", "水", "木", "金", "土"];
  const cells = calendarDays(criteria.month)
    .map((date) => {
      if (!date) return '<div class="calendar-day blank" aria-hidden="true"></div>';

      const day = Number(date.slice(-2));
      const items = reportsByDate.get(date) ?? [];
      const contents = items
        .map(
          (report) => `
            <a class="calendar-report" href="#/reports/${encodeURIComponent(report.reportId)}">
              <span>${escapeHtml(report.holidayTypeName)}</span>
              <span class="number">${escapeHtml(formatMinutes(report.workMinutes))}</span>
            </a>
          `,
        )
        .join("");
      const dateNode = allowNew && items.length === 0
        ? `<a class="day-number new-report-day" href="#/reports/new?date=${date}" aria-label="${escapeHtml(formatDate(date))}の日報を登録">${day}</a>`
        : `<span class="day-number">${day}</span>`;
      const weekday = new Date(`${date}T00:00:00`).getDay();

      return `
        <div class="calendar-day${weekday === 0 ? " sunday" : weekday === 6 ? " saturday" : ""}">
          ${dateNode}
          <div class="calendar-reports">${contents || ""}</div>
        </div>
      `;
    })
    .join("");

  return `
    <section class="panel calendar-panel" aria-labelledby="calendar-heading">
      <div class="panel-heading-row">
        <h2 class="panel-title" id="calendar-heading">日報カレンダー</h2>
        <div class="month-navigation">
          <button class="button secondary compact" id="previous-month" type="button" aria-label="前月">‹</button>
          <strong>${escapeHtml(criteria.month.replace("-", "/"))}</strong>
          <button class="button secondary compact" id="next-month" type="button" aria-label="翌月">›</button>
        </div>
      </div>
      <div class="calendar-grid" role="grid" aria-label="${escapeHtml(criteria.month)}の日報カレンダー">
        ${weekdays.map((weekday) => `<div class="calendar-weekday" role="columnheader">${weekday}</div>`).join("")}
        ${cells}
      </div>
    </section>
  `;
}

function reportTableMarkup(reports: ReportSummary[], user: User): string {
  if (reports.length === 0) {
    return `
      <div class="empty-state">
        <p>該当する日報はありません。</p>
        <p class="muted">検索条件を変更するか、カレンダーから日報を登録してください。</p>
      </div>
    `;
  }

  const rows = reports
    .map((report) => {
      const editable =
        user.role === "EMPLOYEE" &&
        report.employeeUserId === user.userId &&
        (report.approvalStatus === "DRAFT" || report.approvalStatus === "REJECTED");
      return `
        <tr>
          <td class="temporal"><a href="#/reports/${encodeURIComponent(report.reportId)}">${escapeHtml(formatDate(report.reportDate))}</a></td>
          <td>${escapeHtml(report.groupName)}</td>
          <td>${escapeHtml(report.employeeName)}</td>
          <td>${escapeHtml(report.holidayTypeName)}</td>
          <td class="number">${escapeHtml(formatMinutes(report.workMinutes))}</td>
          <td class="number">${escapeHtml(formatMinutes(report.totalWorkItemMinutes))}</td>
          <td><span class="status status-${escapeHtml(report.approvalStatus.toLowerCase())}">${escapeHtml(statusLabel(report.approvalStatus))}</span></td>
          <td>${escapeHtml(formatSubmittedAt(report.submittedAt))}</td>
          <td>${escapeHtml(report.approverName ?? "—")}</td>
          <td>${escapeHtml(formatApprovedAt(report.approvedAt))}</td>
          <td class="action-cell">
            <a class="button secondary compact" href="#/reports/${encodeURIComponent(report.reportId)}${editable ? "/edit" : ""}">${editable ? "編集" : "詳細"}</a>
          </td>
        </tr>
      `;
    })
    .join("");

  return `
    <div class="table-scroll">
      <table class="report-table">
        <thead>
          <tr>
            <th class="temporal">日付</th>
            <th>グループ</th>
            <th>社員名</th>
            <th>休日区分</th>
            <th class="number">実勤務</th>
            <th class="number">作業時間</th>
            <th>承認状態</th>
            <th>提出日時</th>
            <th>承認者</th>
            <th>承認日時</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
  `;
}

function filterMarkup(
  criteria: ReportSearchCriteria,
  masters: MasterData,
  user: User,
): string {
  const employees =
    criteria.groupId && user.role !== "EMPLOYEE"
      ? masters.employees.filter((employee) => employee.groupId === criteria.groupId)
      : masters.employees;
  const elevatedFilter = user.role !== "EMPLOYEE"
    ? `
      <div class="field">
        <label for="group-id">グループ</label>
        <select id="group-id" name="groupId">
          ${optionsMarkup(masters.groups.map((group) => ({ value: group.id, label: group.name })), criteria.groupId, "すべて")}
        </select>
      </div>
      <div class="field">
        <label for="employee-id">社員</label>
        <select id="employee-id" name="employeeId">
          ${optionsMarkup(employees.map((employee) => ({ value: employee.employeeId, label: `${employee.employeeId} ${employee.name}` })), criteria.employeeId, "すべて")}
        </select>
      </div>
    `
    : "";

  return `
    <section class="panel" aria-labelledby="filter-heading">
      <h2 class="panel-title" id="filter-heading">表示条件</h2>
      <form class="filter-form" id="filter-form">
        <div class="field">
          <label for="month">対象年月</label>
          <input id="month" name="month" type="month" value="${escapeHtml(criteria.month)}" />
        </div>
        <div class="field">
          <label for="from">開始日</label>
          <input id="from" name="from" type="date" value="${escapeHtml(criteria.from)}" />
        </div>
        <div class="field">
          <label for="to">終了日</label>
          <input id="to" name="to" type="date" value="${escapeHtml(criteria.to)}" />
        </div>
        ${elevatedFilter}
        <div class="field">
          <label for="approval-status">承認状態</label>
          <select id="approval-status" name="approvalStatus">
            ${optionsMarkup(
              [
                { value: "DRAFT", label: "下書き" },
                { value: "PENDING", label: "承認待ち" },
                { value: "REJECTED", label: "差戻し" },
                { value: "APPROVED", label: "承認済み" },
              ],
              criteria.approvalStatus,
              "すべて",
            )}
          </select>
        </div>
        <div class="field">
          <label for="holiday-type">休日区分</label>
          <select id="holiday-type" name="holidayType">
            ${optionsMarkup(
              masters.holidayTypes.map((holidayType) => ({
                value: holidayType.code,
                label: holidayType.name,
              })),
              criteria.holidayType,
              "すべて",
            )}
          </select>
        </div>
        <div class="filter-actions">
          <button class="button primary" type="submit">検索</button>
          <button class="button secondary" id="reset-filter" type="button">条件をクリア</button>
        </div>
      </form>
    </section>
  `;
}

export async function renderReports(
  root: HTMLElement,
  user: User,
  masters: MasterData,
  criteria: ReportSearchCriteria,
  callbacks: ReportListCallbacks,
  calendarMonth = selectedCalendarMonth ?? criteria.month,
): Promise<void> {
  const render = ++reportListRender;
  selectedCalendarMonth = calendarMonth;
  document.title = "日報カレンダー・一覧 | 日報管理システム";
  root.innerHTML = loadingShell(user, "日報カレンダー・一覧");

  let reports: ReportSummary[] = [];
  let calendarReports: ReportSummary[] = [];
  let loadError: unknown = null;
  try {
    reports = await searchReports(criteria);
    const samePeriod =
      calendarMonth === criteria.month && !criteria.from && !criteria.to;
    calendarReports = samePeriod
      ? reports
      : await searchReports({
          ...criteria,
          month: calendarMonth,
          from: "",
          to: "",
        });
  } catch (error) {
    loadError = error;
  }
  if (!callbacks.isActive() || render !== reportListRender) {
    return;
  }

  const errorMessage = loadError instanceof Error
    ? loadError.message
    : "日報を取得できませんでした。";
  const actions = user.role === "EMPLOYEE"
    ? '<a class="button primary" href="#/reports/new">新規登録</a>'
    : "";
  root.innerHTML = appShell({
    user,
    title: "日報カレンダー・一覧",
    description: "権限範囲内の日報をカレンダーと一覧で確認します。",
    actions,
    content: `
      ${filterMarkup(criteria, masters, user)}
      ${loadError ? errorPanel(errorMessage) : ""}
      ${loadError ? "" : calendarMarkup({ ...criteria, month: calendarMonth }, calendarReports, user)}
      ${loadError ? "" : `
        <section class="panel list-panel" aria-labelledby="list-heading">
          <h2 class="panel-title" id="list-heading">日報一覧 <span class="count">${reports.length}件</span></h2>
          ${reportTableMarkup(reports, user)}
        </section>
      `}
    `,
  });

  if (pendingListPosition && !loadError) {
    const position = pendingListPosition;
    pendingListPosition = null;
    window.requestAnimationFrame(() => {
      const listScroll = root.querySelector<HTMLElement>(
        ".list-panel .table-scroll",
      );
      const calendarScroll = root.querySelector<HTMLElement>(".calendar-panel");
      if (listScroll) listScroll.scrollLeft = position.listScrollLeft;
      if (calendarScroll) calendarScroll.scrollLeft = position.calendarScrollLeft;
      window.scrollTo(position.scrollX, position.scrollY);
    });
  }

  for (const link of root.querySelectorAll<HTMLAnchorElement>(
    'a[href^="#/reports/"]',
  )) {
    link.addEventListener("click", () => {
      pendingListPosition = {
        scrollX: window.scrollX,
        scrollY: window.scrollY,
        listScrollLeft:
          root.querySelector<HTMLElement>(".list-panel .table-scroll")
            ?.scrollLeft ?? 0,
        calendarScrollLeft:
          root.querySelector<HTMLElement>(".calendar-panel")?.scrollLeft ?? 0,
      };
    });
  }

  requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
    "click",
    callbacks.onLogout,
  );

  const form = requiredElement<HTMLFormElement>(root, "#filter-form");
  form.addEventListener("submit", (event) => {
    event.preventDefault();
    const formData = new FormData(form);
    Object.assign(criteria, {
      month: String(formData.get("month") ?? criteria.month),
      from: String(formData.get("from") ?? ""),
      to: String(formData.get("to") ?? ""),
      employeeId: String(formData.get("employeeId") ?? ""),
      groupId: String(formData.get("groupId") ?? ""),
      approvalStatus: String(formData.get("approvalStatus") ?? ""),
      holidayType: String(formData.get("holidayType") ?? ""),
    });
    selectedCalendarMonth = criteria.month;
    void renderReports(root, user, masters, criteria, callbacks);
  });

  const groupSelect = root.querySelector<HTMLSelectElement>("#group-id");
  const employeeSelect = root.querySelector<HTMLSelectElement>("#employee-id");
  groupSelect?.addEventListener("change", () => {
    if (!employeeSelect) return;
    const employees = groupSelect.value
      ? masters.employees.filter(
          (employee) => employee.groupId === groupSelect.value,
        )
      : masters.employees;
    employeeSelect.innerHTML = optionsMarkup(
      employees.map((employee) => ({
        value: employee.employeeId,
        label: `${employee.employeeId} ${employee.name}`,
      })),
      "",
      "すべて",
    );
  });

  requiredElement<HTMLButtonElement>(root, "#reset-filter").addEventListener(
    "click",
    () => {
      criteria.from = "";
      criteria.to = "";
      criteria.employeeId = "";
      criteria.groupId = "";
      criteria.approvalStatus = "";
      criteria.holidayType = "";
      selectedCalendarMonth = criteria.month;
      void renderReports(root, user, masters, criteria, callbacks);
    },
  );

  root.querySelector("#previous-month")?.addEventListener("click", () => {
    void renderReports(
      root,
      user,
      masters,
      criteria,
      callbacks,
      monthShift(calendarMonth, -1),
    );
  });
  root.querySelector("#next-month")?.addEventListener("click", () => {
    void renderReports(
      root,
      user,
      masters,
      criteria,
      callbacks,
      monthShift(calendarMonth, 1),
    );
  });

  root.querySelector("#retry-button")?.addEventListener("click", () => {
    void renderReports(
      root,
      user,
      masters,
      criteria,
      callbacks,
      calendarMonth,
    );
  });
}
