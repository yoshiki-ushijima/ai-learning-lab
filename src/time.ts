import { parseTime } from "./format";
import type {
  BreakPeriod,
  TimeBreakdown,
  WorkTimeType,
} from "./types";

function overlap(start: number, end: number, from: number, to: number): number {
  return Math.max(0, Math.min(end, to) - Math.max(start, from));
}

function sumOverlap(
  start: number,
  end: number,
  ranges: Array<[number, number]>,
): number {
  return ranges.reduce((sum, [from, to]) => sum + overlap(start, end, from, to), 0);
}

function categoryMinutes(
  start: number,
  end: number,
  ranges: Array<[number, number]>,
  breakPeriods: BreakPeriod[],
): number {
  return ranges.reduce((total, [rangeStart, rangeEnd]) => {
    const from = Math.max(start, rangeStart);
    const to = Math.min(end, rangeEnd);
    if (to <= from) {
      return total;
    }

    const breaks = sumOverlap(
      from,
      to,
      breakPeriods.map((period) => [period.startMinutes, period.endMinutes]),
    );
    return total + to - from - breaks;
  }, 0);
}

export function calculateTimeBreakdown(
  startTime: string,
  endTime: string,
  breakPeriods: BreakPeriod[],
  workTimeType: WorkTimeType,
): TimeBreakdown | null {
  const start = parseTime(startTime);
  const end = parseTime(endTime);
  if (start === null || end === null || end <= start) {
    return null;
  }

  const breakMinutes = sumOverlap(
    start,
    end,
    breakPeriods.map((period) => [period.startMinutes, period.endMinutes]),
  );
  const workMinutes = end - start - breakMinutes;
  if (workMinutes <= 0) {
    return null;
  }

  const nightRanges: Array<[number, number]> = workTimeType.nightStartMinutes <
    workTimeType.nightEndMinutes
    ? [
        [
          workTimeType.nightStartMinutes,
          workTimeType.nightEndMinutes,
        ],
      ]
    : [
        [workTimeType.nightStartMinutes, 1440],
        [0, workTimeType.nightEndMinutes],
      ];
  const nightWorkMinutes = categoryMinutes(
    start,
    end,
    nightRanges,
    breakPeriods,
  );
  const regularWorkMinutes = categoryMinutes(
    start,
    end,
    [[workTimeType.regularStartMinutes, workTimeType.regularEndMinutes]],
    breakPeriods,
  );
  const overtimeWorkMinutes = Math.max(
    0,
    workMinutes - regularWorkMinutes - nightWorkMinutes,
  );

  return {
    breakMinutes,
    workMinutes,
    regularWorkMinutes,
    overtimeWorkMinutes,
    nightWorkMinutes,
  };
}
