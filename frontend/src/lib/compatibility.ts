import type { BloodGroup } from "@/types/api";

// Mirror of the backend BloodGroup.compatibleDonors() matrix — the interactive
// public compatibility guide and the emergency fallback hints read from here.
// Kept in lockstep with the server (a Vitest test asserts the universal donor/
// recipient invariants, matching the backend's BloodGroupTest).
export const COMPATIBLE_DONORS: Record<BloodGroup, BloodGroup[]> = {
  "O-": ["O-"],
  "O+": ["O+", "O-"],
  "A-": ["A-", "O-"],
  "A+": ["A+", "A-", "O+", "O-"],
  "B-": ["B-", "O-"],
  "B+": ["B+", "B-", "O+", "O-"],
  "AB-": ["AB-", "A-", "B-", "O-"],
  "AB+": ["AB+", "AB-", "A+", "A-", "B+", "B-", "O+", "O-"],
};

export const ALL_GROUPS: BloodGroup[] = ["O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"];

export function canDonateTo(donor: BloodGroup, recipient: BloodGroup): boolean {
  return COMPATIBLE_DONORS[recipient].includes(donor);
}

// color-blind-safe palette: positive = bright shade, negative = dark of same hue
export const GROUP_COLOR: Record<BloodGroup, string> = {
  "O+": "#D7263D", "O-": "#8C1127",
  "A+": "#1B6CA8", "A-": "#0E3E61",
  "B+": "#2E9E5B", "B-": "#176138",
  "AB+": "#B8860B", "AB-": "#6E5206",
};
