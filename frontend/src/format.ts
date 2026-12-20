export function minutesToTime(value: number | null | undefined): string {
  if (value == null) return '—';
  const hours = Math.floor(value / 60);
  const minutes = value % 60;
  return `${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}`;
}

export function minutesToDuration(value: number | null | undefined): string {
  if (value == null) return '—';
  return `${Math.floor(value / 60)}:${(value % 60).toString().padStart(2, '0')}`;
}

export function durationToMinutes(value: string): number | null {
  const trimmed = value.trim();
  if (!/^\d{1,5}(:\d{1,2})?$/.test(trimmed)) return null;
  if (!trimmed.includes(':')) {
    const digits = trimmed.replace(/^0+(?=\d)/, '');
    if (Number(digits) === 0) return null;
    if (digits.length <= 2) return Number(digits);
    const hours = Number(digits.slice(0, -2));
    const minutes = Number(digits.slice(-2));
    return minutes <= 59 ? hours * 60 + minutes : null;
  }
  const [hours, minutes] = trimmed.split(':').map(Number);
  if (minutes > 59) return null;
  const total = hours * 60 + minutes;
  return total > 0 ? total : null;
}

export function formatDate(date: string): string {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return date;
  return date.replace(/-/g, '/');
}

export function todayIso(): string {
  const now = new Date();
  const local = new Date(now.getTime() - now.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
}

export function currentMonth(): string {
  return todayIso().slice(0, 7);
}

export function monthBounds(month: string): { from: string; to: string } {
  const [year, monthNumber] = month.split('-').map(Number);
  const last = new Date(year, monthNumber, 0).getDate();
  return { from: `${month}-01`, to: `${month}-${last.toString().padStart(2, '0')}` };
}

export function isoDateInMonth(month: string, day: number): string {
  return `${month}-${day.toString().padStart(2, '0')}`;
}

export function displayDateTime(value: string | null | undefined): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat('ja-JP', {
    timeZone: 'Asia/Tokyo',
    year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit',
  }).format(date);
}
