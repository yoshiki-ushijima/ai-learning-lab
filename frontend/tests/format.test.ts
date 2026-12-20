import { describe, expect, it } from 'vitest';
import { durationToMinutes, minutesToDuration, minutesToTime } from '../src/format';

describe('duration conversion', () => {
  it.each([
    ['5', 5], ['130', 90], ['0130', 90], ['1:05', 65], ['00:30', 30],
  ])('converts %s to %i minutes', (input, expected) => {
    expect(durationToMinutes(input)).toBe(expected);
  });

  it.each(['0', '1:60', '-1', '1.5', '0:00', 'abc', ''])('rejects %s', (input) => {
    expect(durationToMinutes(input)).toBeNull();
  });

  it('formats minute values without losing zero', () => {
    expect(minutesToDuration(0)).toBe('0:00');
    expect(minutesToDuration(65)).toBe('1:05');
    expect(minutesToTime(1439)).toBe('23:59');
  });
});
