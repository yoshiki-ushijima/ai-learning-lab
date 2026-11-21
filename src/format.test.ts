import { describe, expect, it } from "vitest";
import {
  calendarDays,
  formatApprovedAt,
  formatDate,
  formatMinutes,
  formatSubmittedAt,
  parseDuration,
  parseTime,
} from "./format";

describe("formatMinutes", () => {
  it("formats durations without losing values above 24 hours", () => {
    expect(formatMinutes(0)).toBe("0:00");
    expect(formatMinutes(5)).toBe("0:05");
    expect(formatMinutes(1500)).toBe("25:00");
    expect(formatMinutes(null)).toBe("—");
  });
});

describe("parseDuration", () => {
  it.each([
    ["130", 90],
    ["800", 480],
    ["30", 30],
    ["5", 5],
    ["1:30", 90],
    ["25:00", 1500],
  ])("parses %s as %i minutes", (input, expected) => {
    expect(parseDuration(input)).toBe(expected);
  });

  it.each(["90", "190", "1.5", "-30", "1:05:00", ""])(
    "rejects invalid duration %s",
    (input) => {
      expect(parseDuration(input)).toBeNull();
    },
  );
});

describe("parseTime", () => {
  it("accepts 24-hour HH:mm values", () => {
    expect(parseTime("00:00")).toBe(0);
    expect(parseTime("23:59")).toBe(1439);
    expect(parseTime("24:00")).toBeNull();
    expect(parseTime("9:00")).toBeNull();
  });
});

describe("calendarDays", () => {
  it("builds complete Sunday-first calendar weeks", () => {
    const days = calendarDays("2026-06");
    expect(days).toHaveLength(35);
    expect(days[0]).toBeNull();
    expect(days[1]).toBe("2026-06-01");
    expect(days.at(-1)).toBeNull();
  });
});

describe("display date formatting", () => {
  it("formats local business dates without timezone conversion", () => {
    expect(formatDate("2026-12-23")).toBe("2026/12/23");
  });

  it("formats audit timestamps in Asia/Tokyo", () => {
    expect(formatSubmittedAt("2026-01-01T15:34:00Z")).toBe(
      "01/02 00:34",
    );
    expect(formatApprovedAt("2026-01-01T15:34:00Z")).toBe(
      "2026/01/02 00:34",
    );
  });
});
