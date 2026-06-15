import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import type {
  ExecutiveAnalytics, InventoryAnalytics, DemandSupplyAnalytics,
  EmergencyAnalytics, DonorBehaviorAnalytics, AiInsightsResponse, ModelForecast,
} from "./types";
import type { BloodGroup } from "@/types/api";

export function useExecutiveAnalytics() {
  return useQuery({ queryKey: ["analytics", "executive"], queryFn: () => api.get<ExecutiveAnalytics>("/analytics/executive") });
}

export function useInventoryAnalytics() {
  return useQuery({ queryKey: ["analytics", "inventory"], queryFn: () => api.get<InventoryAnalytics>("/analytics/inventory") });
}

export function useDemandSupply(granularity: string) {
  return useQuery({
    queryKey: ["analytics", "demand-supply", granularity],
    queryFn: () => api.get<DemandSupplyAnalytics>(`/analytics/demand-supply?granularity=${granularity}`),
  });
}

export function useEmergencyAnalytics() {
  return useQuery({ queryKey: ["analytics", "emergency"], queryFn: () => api.get<EmergencyAnalytics>("/analytics/emergency") });
}

export function useDonorBehavior() {
  return useQuery({ queryKey: ["analytics", "donor-behavior"], queryFn: () => api.get<DonorBehaviorAnalytics>("/analytics/donor-behavior") });
}

export function useAiInsights() {
  return useQuery({ queryKey: ["ai", "insights"], queryFn: () => api.get<AiInsightsResponse>("/ai/insights") });
}

export function useForecast(group: BloodGroup, horizon: string) {
  return useQuery({
    queryKey: ["ai", "forecast", group, horizon],
    queryFn: () => api.get<{ bloodGroup: string; champion: string; models: ModelForecast[] }>(
      `/ai/forecasts?group=${encodeURIComponent(group)}&horizon=${horizon}`),
  });
}
