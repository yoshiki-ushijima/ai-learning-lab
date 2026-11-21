import { loadReport } from "../api";
import { escapeHtml, requiredElement } from "../dom";
import {
  formatDate,
  formatApprovedAt,
  formatJapanTimestamp,
  formatMinutes,
  formatSubmittedAt,
  statusLabel,
} from "../format";
import type { ReportDetail, User } from "../types";
import { appShell, errorPanel, loadingShell } from "./shell";

export interface DetailCallbacks {
  isActive: () => boolean;
  onLogout: () => void;
  onRetry: () => void;
}

function infoItem(
  label: string,
  value: string,
  className = "",
): string {
  return `
    <div class="info-item ${className}">
      <dt>${escapeHtml(label)}</dt>
      <dd>${escapeHtml(value)}</dd>
    </div>
  `;
}

function reportDetailMarkup(report: ReportDetail): string {
  const workItems = report.workItems
    .map(
      (item) => `
        <tr>
          <td>${escapeHtml(item.projectName)}</td>
          <td>${escapeHtml(item.workCategoryName)}</td>
          <td class="number">${escapeHtml(formatMinutes(item.workMinutes))}</td>
        </tr>
      `,
    )
    .join("");

  return `
    <section class="summary-grid" aria-label="日報サマリー">
      ${infoItem("実勤務時間", formatMinutes(report.workMinutes), "summary-card")}
      ${infoItem("作業時間合計", formatMinutes(report.totalWorkItemMinutes), "summary-card")}
      ${infoItem("休日区分", report.holidayTypeName, "summary-card")}
      ${infoItem("承認状態", statusLabel(report.approvalStatus), "summary-card")}
    </section>

    ${report.approvalStatus === "REJECTED" ? `
      <section class="alert error rejection-alert" role="note">
        <strong>差戻し</strong>
        <div>${escapeHtml(report.rejectorName ?? "—")} · ${escapeHtml(formatJapanTimestamp(report.rejectedAt))}</div>
        <div class="preserve-lines">${escapeHtml(report.rejectComment ?? "—")}</div>
      </section>
    ` : ""}

    <section class="panel" aria-labelledby="detail-header-heading">
      <h2 class="panel-title" id="detail-header-heading">日報ヘッダ</h2>
      <dl class="info-grid">
        ${infoItem("日付", formatDate(report.reportDate), "temporal")}
        ${infoItem("社員名", report.employeeName)}
        ${infoItem("所属グループ", report.groupName)}
        ${infoItem("休憩区分", report.breakTypeName ?? "—")}
        ${infoItem("勤務区分", report.workTimeTypeName ?? "—")}
        ${infoItem("勤務開始", report.startTime ?? "—", "temporal")}
        ${infoItem("勤務終了", report.endTime ?? "—", "temporal")}
        ${infoItem("自動休憩", formatMinutes(report.breakMinutes), "number")}
        ${infoItem("通常勤務", formatMinutes(report.regularWorkMinutes), "number")}
        ${infoItem("残業", formatMinutes(report.overtimeWorkMinutes), "number")}
        ${infoItem("深夜", formatMinutes(report.nightWorkMinutes), "number")}
        ${infoItem("備考", report.remarks?.trim() || "—", "wide preserve-lines")}
      </dl>
    </section>

    <section class="panel" aria-labelledby="audit-heading">
      <h2 class="panel-title" id="audit-heading">承認・監査情報</h2>
      <dl class="info-grid">
        ${infoItem("承認状態", statusLabel(report.approvalStatus))}
        ${infoItem("提出日時", formatSubmittedAt(report.submittedAt))}
        ${infoItem("承認者", report.approverName ?? "—")}
        ${infoItem("承認日時", formatApprovedAt(report.approvedAt))}
      </dl>
    </section>

    <section class="panel" aria-labelledby="work-items-heading">
      <h2 class="panel-title" id="work-items-heading">作業明細</h2>
      ${workItems ? `
        <div class="table-scroll">
          <table>
            <thead><tr><th>案件</th><th>作業分類</th><th class="number">作業時間</th></tr></thead>
            <tbody>${workItems}</tbody>
          </table>
        </div>
      ` : '<div class="empty-state compact"><p>作業明細はありません。</p></div>'}
    </section>
  `;
}

export async function renderReportDetail(
  root: HTMLElement,
  user: User,
  reportId: string,
  callbacks: DetailCallbacks,
): Promise<void> {
  const render = ++reportDetailRender;
  document.title = "日報詳細 | 日報管理システム";
  root.innerHTML = loadingShell(user, "日報詳細");

  let report: ReportDetail | null = null;
  let loadError: unknown = null;
  try {
    report = await loadReport(reportId);
  } catch (error) {
    loadError = error;
  }
  if (!callbacks.isActive() || render !== reportDetailRender) {
    return;
  }

  const canEdit =
    report &&
    user.role === "EMPLOYEE" &&
    report.employeeUserId === user.userId &&
    (report.approvalStatus === "DRAFT" || report.approvalStatus === "REJECTED");
  const actions = `
    <a class="button secondary" href="#/reports">一覧へ戻る</a>
    ${canEdit && report ? `<a class="button primary" href="#/reports/${encodeURIComponent(report.reportId)}/edit">編集する</a>` : ""}
  `;
  root.innerHTML = appShell({
    user,
    title: "日報詳細",
    description: "保存された日報ヘッダと作業明細を参照します。",
    actions,
    content: report
      ? reportDetailMarkup(report)
      : errorPanel(
          loadError instanceof Error
            ? loadError.message
            : "日報を取得できませんでした。",
        ),
  });

  requiredElement<HTMLButtonElement>(root, "#logout-button").addEventListener(
    "click",
    callbacks.onLogout,
  );
  root.querySelector("#retry-button")?.addEventListener("click", callbacks.onRetry);
}

let reportDetailRender = 0;
