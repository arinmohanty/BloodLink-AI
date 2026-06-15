import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import type { DonorMe, EligibilityResult, PageResponse } from "@/types/api";

export interface DonorAlertView {
  alertId: string;
  response: "PENDING" | "ACCEPTED" | "DECLINED" | "EXPIRED";
  sentAt: string;
}

export function useDonorProfile() {
  return useQuery({ queryKey: qk.donor.me, queryFn: () => api.get<DonorMe>("/donors/me") });
}

export function useEligibility() {
  return useQuery({
    queryKey: qk.donor.eligibility,
    queryFn: () => api.get<EligibilityResult>("/donors/me/eligibility"),
  });
}

export function useDonorAlerts(page = 0) {
  return useQuery({
    queryKey: qk.donor.alerts(page),
    queryFn: () => api.get<PageResponse<DonorAlertView>>(`/donors/me/alerts?page=${page}`),
  });
}

export function useRespondToAlert() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ alertId, response, declineReason }: { alertId: string; response: "ACCEPTED" | "DECLINED"; declineReason?: string }) =>
      api.post(`/donors/me/alerts/${alertId}/respond`, { response, declineReason }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["donor", "alerts"] }),
  });
}

export function useUpdateDonorProfile() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: Partial<DonorMe>) => api.put<DonorMe>("/donors/me", body),
    onSuccess: () => qc.invalidateQueries({ queryKey: qk.donor.me }),
  });
}

export interface PublicCamp {
  name: string;
  venue: string;
  city: string;
  district: string;
  startsAt: string;
  endsAt: string;
}

export function useNearbyCamps(city?: string) {
  return useQuery({
    queryKey: qk.public.camps(city),
    queryFn: () => api.get<PublicCamp[]>(`/public/camps${city ? `?city=${encodeURIComponent(city)}` : ""}`, { auth: false }),
  });
}
