import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import type { BloodComponent, BloodGroup, BloodRequestView, PageResponse, Priority, RequestStatus } from "@/types/api";

export interface TimelineEntry {
  fromStatus: string | null;
  toStatus: string;
  note: string | null;
  at: string;
}

export function useRequests(filters: { status?: RequestStatus; page: number }) {
  const params = new URLSearchParams();
  if (filters.status) params.set("status", filters.status);
  params.set("page", String(filters.page));
  return useQuery({
    queryKey: qk.requests.list(filters),
    queryFn: () => api.get<PageResponse<BloodRequestView>>(`/blood-requests?${params}`),
  });
}

export function useRequest(id: string) {
  return useQuery({
    queryKey: qk.requests.detail(id),
    queryFn: () => api.get<BloodRequestView>(`/blood-requests/${id}`),
    enabled: !!id,
  });
}

export function useRequestTimeline(id: string) {
  return useQuery({
    queryKey: qk.requests.timeline(id),
    queryFn: () => api.get<TimelineEntry[]>(`/blood-requests/${id}/timeline`),
    enabled: !!id,
  });
}

export interface CreateRequestInput {
  bloodGroup: BloodGroup;
  component: BloodComponent;
  unitsRequested: number;
  priority: Priority;
  neededBy?: string;
  notes?: string;
}

export function useCreateRequest() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateRequestInput) => api.post<BloodRequestView>("/blood-requests", body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["requests"] }),
  });
}

// Bank actions — pessimistic; a 409 UNIT_CONFLICT bubbles up so the approve dialog
// can re-suggest FEFO units instead of losing the operator's work.
export function useApproveRequest() {
  const qc = useQueryClient();
  return useMutation<BloodRequestView, ApiError, { id: string; unitIds: string[] }>({
    mutationFn: ({ id, unitIds }) => api.post<BloodRequestView>(`/blood-requests/${id}/approve`, { unitIds }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["requests"] }),
  });
}

export function useRejectRequest() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, reason }: { id: string; reason: string }) =>
      api.post<BloodRequestView>(`/blood-requests/${id}/reject`, { reason }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["requests"] }),
  });
}

export function useDistributeRequest() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, unitIds, handoverNote }: { id: string; unitIds: string[]; handoverNote?: string }) =>
      api.post<BloodRequestView>(`/blood-requests/${id}/distribute`, { unitIds, handoverNote }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["requests"] }),
  });
}

export function useCancelRequest() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api.post<BloodRequestView>(`/blood-requests/${id}/cancel`),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["requests"] }),
  });
}
