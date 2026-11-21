const japanDateFormatter = new Intl.DateTimeFormat("ja-JP", {
  timeZone: "Asia/Tokyo",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

const japanDateTimeFormatter = new Intl.DateTimeFormat("ja-JP", {
  timeZone: "Asia/Tokyo",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
  hour12: false,
});

const submittedAtFormatter = new Intl.DateTimeFormat("ja-JP", {
  timeZone: "Asia/Tokyo",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

const approvedAtFormatter = new Intl.DateTimeFormat("ja-JP", {
  timeZone: "Asia/Tokyo",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hour12: false,
});

const japanIsoDateFormatter = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Asia/Tokyo",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

export function formatMinutes(value: number | null | undefined): string {
  if (value === null || value === undefined) {
    return "—";
  }

  const hours = Math.floor(value / 60);
  const minutes = value % 60;
  return `${hours}:${String(minutes).padStart(2, "0")}`;
}

export function parseTime(value: string): number | null {
  const match = /^(\d{2}):(\d{2})$/.exec(value);
  if (!match) {
    return null;
  }

  const hours = Number(match[1]);
  const minutes = Number(match[2]);
  if (hours > 23 || minutes > 59) {
    return null;
  }

  return hours * 60 + minutes;
}

export function minutesToTime(value: number | null): string {
  if (value === null) {
    return "—";
  }

  const hours = Math.floor(value / 60);
  const minutes = value % 60;
  return `${String(hours).padStart(2, "0")}:${String(minutes).padStart(2, "0")}`;
}

export function parseDuration(value: string): number | null {
  const colonMatch = /^(\d+):(\d{2})$/.exec(value);
  if (colonMatch) {
    const minutes = Number(colonMatch[2]);
    return minutes <= 59 ? Number(colonMatch[1]) * 60 + minutes : null;
  }

  const digitMatch = /^\d+$/.exec(value);
  if (!digitMatch) {
    return null;
  }

  const digits = value.padStart(2, "0");
  const minutes = Number(digits.slice(-2));
  const hours = Number(digits.slice(0, -2) || "0");
  return minutes <= 59 ? hours * 60 + minutes : null;
}

export function formatDate(value: string): string {
  const [year, month, day] = value.split("-");
  return year && month && day ? `${year}/${month}/${day}` : value;
}

export function todayIso(): string {
  const parts = japanIsoDateFormatter.formatToParts(new Date());
  const values = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  return `${values.year}-${values.month}-${values.day}`;
}

export function currentMonth(): string {
  return todayIso().slice(0, 7);
}

export function formatJapanTimestamp(
  value: string | null | undefined,
  includeSeconds = true,
): string {
  if (!value) {
    return "—";
  }

  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }

  const formatter = includeSeconds ? japanDateTimeFormatter : japanDateFormatter;
  return formatter.format(date);
}

export function formatAuditDate(value: string | null | undefined): string {
  return formatJapanTimestamp(value, false);
}

export function formatSubmittedAt(value: string | null | undefined): string {
  return formatWith(value, submittedAtFormatter);
}

export function formatApprovedAt(value: string | null | undefined): string {
  return formatWith(value, approvedAtFormatter);
}

function formatWith(
  value: string | null | undefined,
  formatter: Intl.DateTimeFormat,
): string {
  if (!value) {
    return "—";
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : formatter.format(date);
}

export function statusLabel(status: string): string {
  const labels: Record<string, string> = {
    DRAFT: "下書き",
    PENDING: "承認待ち",
    REJECTED: "差戻し",
    APPROVED: "承認済み",
  };
  return labels[status] ?? status;
}

export function roleLabel(role: string): string {
  const labels: Record<string, string> = {
    EMPLOYEE: "社員",
    MANAGER: "上長",
    ADMIN: "管理者",
  };
  return labels[role] ?? role;
}

export function isMonthDate(value: string): boolean {
  return /^\d{4}-\d{2}$/.test(value);
}

export function calendarDays(month: string): Array<string | null> {
  if (!isMonthDate(month)) {
    return [];
  }

  const [yearText, monthText] = month.split("-");
  const year = Number(yearText);
  const monthIndex = Number(monthText) - 1;
  if (monthIndex < 0 || monthIndex > 11) {
    return [];
  }

  const firstWeekday = new Date(year, monthIndex, 1).getDay();
  const lastDay = new Date(year, monthIndex + 1, 0).getDate();
  const days: Array<string | null> = Array.from({ length: firstWeekday }, () => null);

  for (let day = 1; day <= lastDay; day += 1) {
    days.push(
      `${yearText}-${monthText}-${String(day).padStart(2, "0")}`,
    );
  }

  while (days.length % 7 !== 0) {
    days.push(null);
  }

  return days;
}
