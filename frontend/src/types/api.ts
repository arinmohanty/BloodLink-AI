// Hand-authored mirror of the backend DTOs (api-design.md). In CI these are
// generated from the live OpenAPI spec (openapi-typescript) so the frontend
// cannot silently drift from the contract; this file is the dev-time stand-in.

export type Role =
  | "SUPER_ADMIN"
  | "BLOOD_BANK_ADMIN"
  | "HOSPITAL_ADMIN"
  | "DONOR"
  | "PATIENT"
  | "EMERGENCY_OPERATOR";

export type BloodGroup = "A+" | "A-" | "B+" | "B-" | "AB+" | "AB-" | "O+" | "O-";
export type BloodComponent = "WHOLE_BLOOD" | "RBC" | "PLASMA" | "PLATELETS";
export type UnitStatus =
  | "COLLECTED" | "TESTING" | "AVAILABLE" | "RESERVED"
  | "DISTRIBUTED" | "EXPIRED" | "DISCARDED";
export type RequestStatus =
  | "PENDING" | "APPROVED" | "PARTIALLY_FULFILLED"
  | "FULFILLED" | "REJECTED" | "CANCELLED";
export type Priority = "ROUTINE" | "URGENT" | "CRITICAL";
export type RiskLevel = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** RFC 7807 problem+json shape returned on every error (api-design.md §2). */
export interface ProblemDetail {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  code?: string;
  requestId?: string;
  errors?: { field: string; message: string }[];
}

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

export interface Me {
  userId: string;
  email: string;
  fullName: string | null;
  role: Role;
  tenantId: string | null;
}

export interface DonorMe {
  donorId: string;
  bloodGroup: BloodGroup;
  bloodGroupVerified: boolean;
  dateOfBirth: string;
  gender: string;
  weightKg: number | null;
  city: string | null;
  district: string | null;
  state: string | null;
  latitude: number | null;
  longitude: number | null;
  lastDonationDate: string | null;
  alertConsent: boolean;
  alertRadiusKm: number;
}

export interface EligibilityResult {
  verdict: "ELIGIBLE" | "TEMPORARILY_DEFERRED" | "PERMANENTLY_DEFERRED" | "CONSULT_STAFF";
  nextEligibleDate: string | null;
  reasons: string[];
}

export interface BloodRequestView {
  id: string;
  trackingCode: string;
  origin: "HOSPITAL" | "OPERATOR" | "PUBLIC";
  hospitalId: string | null;
  assignedBloodBankId: string | null;
  bloodGroup: BloodGroup;
  component: BloodComponent;
  unitsRequested: number;
  unitsFulfilled: number;
  priority: Priority;
  status: RequestStatus;
  rejectionReason: string | null;
  neededBy: string | null;
  notes: string | null;
  createdAt: string;
}

export interface UnitView {
  id: string;
  unitNumber: string;
  bloodGroup: BloodGroup;
  component: BloodComponent;
  status: UnitStatus;
  collectedOn: string;
  expiryDate: string | null;
  discardReason: string | null;
}

export interface ScoreFactor {
  name: string;
  weight: number;
  normalized: number;
  detail: string;
}

export interface MatchedDonor {
  donorId: string;
  displayName: string;
  bloodGroup: BloodGroup;
  distanceKm: number;
  daysSinceLastDonation: number | null;
  historicalResponseRate: number;
  predictedResponseProb: number | null;
  totalScore: number;
  factors: ScoreFactor[];
}

export interface MatchResult {
  degraded: boolean;
  donors: MatchedDonor[];
}

export interface NotificationView {
  id: string;
  type: string;
  title: string;
  body: string;
  linkPath: string | null;
  read: boolean;
  createdAt: string;
}

export interface PublicStats {
  donors: number;
  unitsAvailable: number;
  hospitals: number;
  asOf: string;
}
