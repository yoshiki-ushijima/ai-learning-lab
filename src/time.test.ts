import { describe, expect, it } from "vitest";
import { calculateTimeBreakdown } from "./time";
import type { BreakPeriod, WorkTimeType } from "./types";

const breakPeriods: BreakPeriod[] = [
  { startMinutes: 720, endMinutes: 780, displayOrder: 1 },
];

const workTimeType: WorkTimeType = {
  id: "WT001",
  name: "標準勤務",
  displayOrder: 1,
  enabled: true,
  regularStartMinutes: 540,
  regularEndMinutes: 1080,
  nightStartMinutes: 1320,
  nightEndMinutes: 300,
};

describe("calculateTimeBreakdown", () => {
  it("calculates a standard 9:00 to 18:00 workday", () => {
    expect(
      calculateTimeBreakdown("09:00", "18:00", breakPeriods, workTimeType),
    ).toEqual({
      breakMinutes: 60,
      workMinutes: 480,
      regularWorkMinutes: 480,
      overtimeWorkMinutes: 0,
      nightWorkMinutes: 0,
    });
  });

  it("separates overtime and night work", () => {
    expect(
      calculateTimeBreakdown("16:00", "23:00", breakPeriods, workTimeType),
    ).toEqual({
      breakMinutes: 0,
      workMinutes: 420,
      regularWorkMinutes: 120,
      overtimeWorkMinutes: 240,
      nightWorkMinutes: 60,
    });
  });

  it("deducts a break overlapping the night period", () => {
    const nightBreak: BreakPeriod[] = [
      { startMinutes: 1380, endMinutes: 1410, displayOrder: 1 },
    ];
    expect(
      calculateTimeBreakdown("22:00", "23:59", nightBreak, workTimeType),
    ).toEqual({
      breakMinutes: 30,
      workMinutes: 89,
      regularWorkMinutes: 0,
      overtimeWorkMinutes: 0,
      nightWorkMinutes: 89,
    });
  });

  it("rejects reversed or invalid times", () => {
    expect(
      calculateTimeBreakdown("18:00", "09:00", breakPeriods, workTimeType),
    ).toBeNull();
    expect(
      calculateTimeBreakdown("", "09:00", breakPeriods, workTimeType),
    ).toBeNull();
  });
});
