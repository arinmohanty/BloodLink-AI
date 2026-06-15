import { describe, it, expect } from "vitest";
import { formatDate, distance, percent, relativeTime } from "./format";

describe("format helpers", () => {
  it("formatDate renders a readable date and handles null", () => {
    expect(formatDate(null)).toBe("—");
    expect(formatDate("2026-06-13")).toMatch(/2026/);
  });

  it("distance switches between metres and km", () => {
    expect(distance(null)).toBe("—");
    expect(distance(0.4)).toBe("400 m");
    expect(distance(12.34)).toBe("12.3 km");
  });

  it("percent scales a 0-1 ratio", () => {
    expect(percent(0.5)).toBe("50%");
    expect(percent(0.123, 1)).toBe("12.3%");
  });

  it("relativeTime returns a recent-relative phrase", () => {
    const tenMinAgo = new Date(Date.now() - 10 * 60_000).toISOString();
    expect(relativeTime(tenMinAgo)).toMatch(/minute/);
  });
});
