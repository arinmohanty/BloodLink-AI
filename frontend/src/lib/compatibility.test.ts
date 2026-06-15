import { describe, it, expect } from "vitest";
import { ALL_GROUPS, COMPATIBLE_DONORS, canDonateTo } from "./compatibility";
import type { BloodGroup } from "@/types/api";

// Mirrors the backend BloodGroupTest invariants — these two matrices must agree.
describe("blood compatibility matrix", () => {
  it("O- is the universal red-cell donor", () => {
    for (const recipient of ALL_GROUPS) {
      expect(canDonateTo("O-", recipient)).toBe(true);
    }
  });

  it("AB+ is the universal recipient", () => {
    expect(COMPATIBLE_DONORS["AB+"].sort()).toEqual([...ALL_GROUPS].sort());
  });

  it("Rh- recipients never accept Rh+ donors", () => {
    const rhNeg: BloodGroup[] = ["A-", "B-", "AB-", "O-"];
    for (const recipient of rhNeg) {
      for (const donor of COMPATIBLE_DONORS[recipient]) {
        expect(donor.endsWith("-")).toBe(true);
      }
    }
  });

  it("exact match is always compatible", () => {
    for (const g of ALL_GROUPS) {
      expect(canDonateTo(g, g)).toBe(true);
    }
  });
});
