import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import type { MatchResult } from "@/types/api";

export interface AlertSummary {
  alertId: string;
  donorId: string;
  wave: number;
  response: "PENDING" | "ACCEPTED" | "DECLINED" | "EXPIRED";
  sentAt: string;
  respondedAt: string | null;
}

export function useMatchDonors() {
  return useMutation({
    mutationFn: ({ requestId, lat, lng, radiusKm, limit }: { requestId: string; lat: number; lng: number; radiusKm?: number; limit?: number }) =>
      api.post<MatchResult>(`/emergency/${requestId}/match`, { lat, lng, radiusKm, limit }),
  });
}

export function useSendWave() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ requestId, donorIds }: { requestId: string; donorIds: string[] }) =>
      api.post<AlertSummary[]>(`/emergency/${requestId}/alert-waves`, { donorIds }),
    onSuccess: (_d, v) => qc.invalidateQueries({ queryKey: qk.emergency.alerts(v.requestId) }),
  });
}

export function useEmergencyAlerts(requestId: string) {
  return useQuery({
    queryKey: qk.emergency.alerts(requestId),
    queryFn: () => api.get<AlertSummary[]>(`/emergency/${requestId}/alerts`),
    enabled: !!requestId,
  });
}
