import { afterEach, describe, expect, it, vi } from 'vitest';
import { formatUtcDate } from '../src/features/date/utc-date';

afterEach(() => {
  vi.useRealTimers();
});

describe('deterministic clock behavior', () => {
  it('formats the same UTC date when the system clock is fixed', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-11-22T23:59:59.999Z'));

    expect(formatUtcDate(new Date())).toBe('2026-11-22');
  });
});
