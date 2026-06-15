import type { BloodGroup } from "@/types/api";

// Analytics response shapes — the contract the backend AnalyticsController serves
// (api-design §3.9). Mirrored as Java DTOs on the backend side.

export interface Recommendation {
  id: string;
  severity: "INFO" | "WARNING" | "CRITICAL";
  text: string;
  actionPath?: string | null;
}

export interface ExecutiveAnalytics {
  totalDonors: number;
  activeDonors: number;
  unitsAvailable: number;
  hospitalsConnected: number;
  emergencyRequests7d: number;
  criticalGroups: BloodGroup[];
  demandSupply: { period: string; demand: number; supply: number }[];
  recommendations: Recommendation[];
}

export interface InventoryAnalytics {
  byGroup: { group: BloodGroup; available: number; reserved: number; expiringSoon: number }[];
  statusBreakdown: { status: string; count: number }[];
  weeklyFlow: { week: string; collected: number; distributed: number; expired: number }[];
}

export interface DemandSupplyAnalytics {
  granularity: string;
  series: { period: string; demand: number; supply: number }[];
  insight: string;
}

export interface EmergencyAnalytics {
  matchRatePct: number;
  successRatePct: number;
  avgFulfillmentHours: number;
  funnel: { stage: string; count: number }[];
  trend: { day: string; created: number; fulfilled: number }[];
}

export interface DonorBehaviorAnalytics {
  activeDonors: number;
  inactiveDonors: number;
  retentionRatePct: number;
  frequencyBuckets: { bucket: string; count: number }[];
  lapsing: { donorId: string; name: string; lastDonation: string | null }[];
}

export interface AiInsight {
  id: string;
  severity: "INFO" | "WARNING" | "CRITICAL";
  title: string;
  detail: string;
}

export interface ForecastPoint {
  periodStart: string;
  predictedUnits: number;
  lowerBound: number;
  upperBound: number;
}

export interface ModelForecast {
  modelName: string;
  horizon: string;
  mape: number | null;
  points: ForecastPoint[];
}

export interface ShortageItem {
  bloodGroup: BloodGroup;
  riskLevel: "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
  daysUntilShortage: number | null;
  recommendation: string;
}

export interface AiInsightsResponse {
  insights: AiInsight[];
  shortages: ShortageItem[];
}
