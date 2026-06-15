import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import type { BloodComponent, BloodGroup, PageResponse, UnitStatus, UnitView } from "@/types/api";

export interface InventorySummary {
  countsByGroupAndStatus: Record<string, Record<string, number>>;
  expiringWithin7Days: number;
}

export interface AvailabilityEntry {
  bloodBankId: string;
  bloodBankName: string;
  city: string | null;
  distanceKm: number | null;
  bloodGroup: BloodGroup;
  component: BloodComponent;
  availableUnits: number;
}

export function useInventorySummary() {
  return useQuery({ queryKey: qk.inventory.summary, queryFn: () => api.get<InventorySummary>("/inventory/summary") });
}

export function useUnits(filters: { group?: BloodGroup; component?: BloodComponent; status?: UnitStatus; page: number }) {
  const params = new URLSearchParams();
  if (filters.group) params.set("group", filters.group);
  if (filters.component) params.set("component", filters.component);
  if (filters.status) params.set("status", filters.status);
  params.set("page", String(filters.page));
  return useQuery({
    queryKey: qk.inventory.units(filters),
    queryFn: () => api.get<PageResponse<UnitView>>(`/units?${params}`),
  });
}

export function useAvailability(filters: { group?: BloodGroup; lat?: number; lng?: number }) {
  const params = new URLSearchParams();
  if (filters.group) params.set("group", filters.group);
  if (filters.lat != null) params.set("lat", String(filters.lat));
  if (filters.lng != null) params.set("lng", String(filters.lng));
  return useQuery({
    queryKey: qk.inventory.availability(filters),
    queryFn: () => api.get<AvailabilityEntry[]>(`/inventory/availability?${params}`),
  });
}

export interface CollectionInput {
  donorId: string;
  unitNumber: string;
  component: BloodComponent;
  volumeMl: number;
  hemoglobinGDl?: number;
  donationDate: string;
}

export function useRecordCollection() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CollectionInput) => api.post<UnitView>("/collections", body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["inventory"] }),
  });
}

export function useSubmitTestResults() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ unitId, results }: { unitId: string; results: { testType: string; result: "PASS" | "FAIL" }[] }) =>
      api.post<UnitView>(`/units/${unitId}/test-results`, { results }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["inventory"] }),
  });
}

export function useDiscardUnit() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ unitId, reason }: { unitId: string; reason: string }) =>
      api.post<UnitView>(`/units/${unitId}/discard`, { reason }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ["inventory"] }),
  });
}
