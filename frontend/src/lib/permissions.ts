import type { Role } from "@/types/api";

// Frontend projection of the PRD §5 permissions matrix. Drives sidebar items and
// route guards so navigation matches what the backend will actually authorize —
// the backend remains the enforcement point; this is UX, not security.
export type Permission =
  | "inventory.manage"
  | "requests.create"
  | "requests.fulfill"
  | "emergency.operate"
  | "campaigns.manage"
  | "analytics.global"
  | "analytics.scoped"
  | "ai.insights"
  | "admin.users"
  | "audit.view";

const MATRIX: Record<Role, Permission[]> = {
  SUPER_ADMIN: ["analytics.global", "analytics.scoped", "ai.insights", "admin.users", "audit.view", "campaigns.manage"],
  BLOOD_BANK_ADMIN: ["inventory.manage", "requests.fulfill", "campaigns.manage", "analytics.scoped", "ai.insights", "audit.view"],
  HOSPITAL_ADMIN: ["requests.create", "analytics.scoped"],
  EMERGENCY_OPERATOR: ["requests.create", "emergency.operate", "analytics.scoped", "ai.insights"],
  DONOR: [],
  PATIENT: ["requests.create"],
};

export function can(role: Role, permission: Permission): boolean {
  return MATRIX[role]?.includes(permission) ?? false;
}

export const HOME_ROUTE: Record<Role, string> = {
  SUPER_ADMIN: "/admin",
  BLOOD_BANK_ADMIN: "/bank",
  HOSPITAL_ADMIN: "/hospital",
  EMERGENCY_OPERATOR: "/emergency",
  DONOR: "/donor",
  PATIENT: "/me/requests",
};
