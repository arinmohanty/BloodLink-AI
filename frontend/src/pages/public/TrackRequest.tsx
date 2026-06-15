import { useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import type { BloodGroup, RequestStatus } from "@/types/api";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ErrorState } from "@/components/shared/states";
import { formatDateTime } from "@/lib/format";

interface Tracking {
  trackingCode: string;
  bloodGroup: BloodGroup;
  unitsRequested: number;
  unitsFulfilled: number;
  status: RequestStatus;
  createdAt: string;
}

// Public, sanitized status view (US-2.4). No parties, no internals.
export function TrackRequest() {
  const { code = "" } = useParams();
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["track", code],
    queryFn: () => api.get<Tracking>(`/public/requests/${code}`, { auth: false }),
    refetchInterval: 30_000,
  });

  return (
    <div className="container max-w-md space-y-6 py-12">
      <h1 className="text-2xl font-semibold">Track request</h1>
      {isLoading && <div className="h-40 animate-pulse rounded-lg bg-muted" />}
      {isError && <ErrorState message="Request not found. Check your tracking code." onRetry={refetch} />}
      {data && (
        <Card>
          <CardHeader className="flex-row items-center justify-between space-y-0">
            <CardTitle className="font-mono">{data.trackingCode}</CardTitle>
            <StatusBadge status={data.status} />
          </CardHeader>
          <CardContent className="space-y-3 text-sm">
            <Row label="Blood group"><BloodGroupChip group={data.bloodGroup} /></Row>
            <Row label="Units">{data.unitsFulfilled} / {data.unitsRequested} fulfilled</Row>
            <Row label="Submitted">{formatDateTime(data.createdAt)}</Row>
          </CardContent>
        </Card>
      )}
    </div>
  );
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex items-center justify-between">
      <span className="text-muted-foreground">{label}</span>
      <span className="font-medium">{children}</span>
    </div>
  );
}
