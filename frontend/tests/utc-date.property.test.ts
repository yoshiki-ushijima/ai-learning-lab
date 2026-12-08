import { describe, expect, it } from 'vitest';
import fc from 'fast-check';
import { formatUtcDate } from '../src/features/date/utc-date';

describe('formatUtcDate', () => {
  it('returns the UTC calendar date in ISO format for every valid date', () => {
    fc.assert(
      fc.property(
        fc.integer({ min: 0, max: Date.parse('2100-12-31T23:59:59.999Z') }),
        (timestamp) => {
          const date = new Date(timestamp);
          const expected = [
            date.getUTCFullYear().toString().padStart(4, '0'),
            (date.getUTCMonth() + 1).toString().padStart(2, '0'),
            date.getUTCDate().toString().padStart(2, '0'),
          ].join('-');

          expect(formatUtcDate(date)).toBe(expected);
        },
      ),
      { seed: 20261122, numRuns: 1000, endOnFailure: true },
    );
  });

  it('rejects an invalid date', () => {
    expect(() => formatUtcDate(new Date(Number.NaN))).toThrow('Invalid date');
  });
});
