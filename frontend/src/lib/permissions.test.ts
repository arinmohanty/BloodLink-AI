import { describe, it, expect } from "vitest";
import { can, HOME_ROUTE } from "./permissions";

// The frontend permission projection must match the PRD §5 matrix that the
// backend enforces (this is UX, the backend is the security boundary).
describe("permissions matrix", () => {
  it("only blood bank admins manage inventory", () => {
    expect(can("BLOOD_BANK_ADMIN", "inventory.manage")).toBe(true);
    expect(can("HOSPITAL_ADMIN", "inventory.manage")).toBe(false);
    expect(can("DONOR", "inventory.manage")).toBe(false);
  });

  it("only super admins see global analytics and manage users", () => {
    expect(can("SUPER_ADMIN", "analytics.global")).toBe(true);
    expect(can("SUPER_ADMIN", "admin.users")).toBe(true);
    expect(can("BLOOD_BANK_ADMIN", "analytics.global")).toBe(false);
  });

  it("hospital admins and operators can create requests; donors cannot", () => {
    expect(can("HOSPITAL_ADMIN", "requests.create")).toBe(true);
    expect(can("EMERGENCY_OPERATOR", "requests.create")).toBe(true);
    expect(can("DONOR", "requests.create")).toBe(false);
  });

  it("every role has a home route", () => {
    for (const role of ["SUPER_ADMIN", "BLOOD_BANK_ADMIN", "HOSPITAL_ADMIN", "DONOR", "PATIENT", "EMERGENCY_OPERATOR"] as const) {
      expect(HOME_ROUTE[role]).toMatch(/^\//);
    }
  });
});
