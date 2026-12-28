import { describe, expect, it, vi } from 'vitest';
import {
  currentMonth,
  displayDateTime,
  durationToMinutes,
  formatDate,
  isoDateInMonth,
  minutesToDuration,
  minutesToTime,
  monthBounds,
  todayIso,
} from '../src/format';

describe('duration conversion', () => {
  // 正常入力を分単位へ変換する。
  it.each([
    ['5', 5], ['130', 90], ['0130', 90], ['1:05', 65], ['00:30', 30],
  ])('converts %s to %i minutes', (input, expected) => {
    expect(durationToMinutes(input)).toBe(expected);
  });

  // 不正フォーマットは受け付けない。
  it.each(['0', '1:60', '-1', '1.5', '0:00', 'abc', ''])('rejects %s', (input) => {
    expect(durationToMinutes(input)).toBeNull();
  });

  // 表示フォーマット境界を確認する。
  it('formats minute values without losing zero', () => {
    expect(minutesToDuration(0)).toBe('0:00');
    expect(minutesToDuration(65)).toBe('1:05');
    expect(minutesToDuration(24 * 60)).toBe('24:00');
    expect(minutesToDuration(null)).toBe('—');
    expect(minutesToDuration(undefined)).toBe('—');
    expect(minutesToTime(1439)).toBe('23:59');
    expect(minutesToTime(0)).toBe('00:00');
    expect(minutesToTime(null)).toBe('—');
    expect(minutesToTime(undefined)).toBe('—');
  });

  // 日付文字列はISO形式のみ整形する。
  it('formats dates only when iso format', () => {
    expect(formatDate('2026-12-28')).toBe('2026/12/28');
    expect(formatDate('2026/12/28')).toBe('2026/12/28');
  });

  // 月境界と日付合成を確認する。
  it('builds month helper values', () => {
    expect(monthBounds('2024-02')).toEqual({ from: '2024-02-01', to: '2024-02-29' });
    expect(monthBounds('2026-11')).toEqual({ from: '2026-11-01', to: '2026-11-30' });
    expect(isoDateInMonth('2026-12', 3)).toBe('2026-12-03');
  });

  // ローカル日付由来の年月を返す。
  it('returns today and current month with local timezone handling', () => {
    const nowSpy = vi.spyOn(Date, 'now').mockReturnValue(new Date('2026-12-28T14:59:00.000Z').getTime());
    const RealDate = Date;
    vi.stubGlobal('Date', class extends RealDate {
      constructor(value?: string | number | Date) {
        super(value ?? RealDate.now());
      }
      static now(): number {
        return RealDate.now();
      }
    });
    expect(todayIso()).toBe('2026-12-28');
    expect(currentMonth()).toBe('2026-12');
    nowSpy.mockRestore();
    vi.unstubAllGlobals();
  });

  // 表示日時は不正値をそのまま返す。
  it('formats date-time for ja-JP and handles invalid values', () => {
    const formatted = displayDateTime('2026-12-28T12:34:00.000Z');
    expect(formatted).toMatch(/2026\/12\/28/);
    expect(formatted).toMatch(/21:34/);
    expect(displayDateTime('not-a-date')).toBe('not-a-date');
    expect(displayDateTime('')).toBe('—');
    expect(displayDateTime(null)).toBe('—');
    expect(displayDateTime(undefined)).toBe('—');
  });
});
