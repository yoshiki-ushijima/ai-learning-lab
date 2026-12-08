export function formatUtcDate(date: Date): string {
  if (Number.isNaN(date.getTime())) {
    throw new RangeError('Invalid date');
  }

  return date.toISOString().slice(0, 10);
}
