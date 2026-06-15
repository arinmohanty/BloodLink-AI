import { useParams, Link } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { useRequest, useRequestTimeline, useCancelRequest } from "@/features/requests/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { ErrorState } from "@/components/shared/states";
import { formatDateTime } from "@/lib/format";

export function RequestDetail() {
  const { id = "" } = useParams();
  const { data: req, isLoading, isError, refetch } = useRequest(id);
  const { data: timeline } = useRequestTimeline(id);
  const cancel = useCancelRequest();

  if (isError) return <ErrorState message="Request not found." onRetry={refetch} />;

  return (
    <div>
      <Button asChild variant="ghost" size="sm" className="mb-2">
        <Link to="/hospital/requests"><ArrowLeft className="size-4" /> Back to requests</Link>
      </Button>

      {isLoading || !req ? (
        <div className="h-40 animate-pulse rounded-lg bg-muted" />
      ) : (
        <>
          <PageHeader
            title={req.trackingCode}
            description="Request detail and live status timeline"
            action={
              ["PENDING", "APPROVED"].includes(req.status) ? (
                <Button variant="outline" disabled={cancel.isPending}
                  onClick={() => { if (confirm("Cancel this request? Reserved units will be released.")) cancel.mutate(id); }}>
                  Cancel request
                </Button>
              ) : undefined
            }
          />

          <div className="grid gap-6 lg:grid-cols-3">
            <Card className="lg:col-span-1">
              <CardHeader><CardTitle>Summary</CardTitle></CardHeader>
              <CardContent className="space-y-3 text-sm">
                <Row label="Status"><StatusBadge status={req.status} /></Row>
                <Row label="Priority"><StatusBadge status={req.priority} /></Row>
                <Row label="Group"><BloodGroupChip group={req.bloodGroup} /></Row>
                <Row label="Component">{req.component.replace("_", " ")}</Row>
                <Row label="Units">{req.unitsFulfilled} / {req.unitsRequested} fulfilled</Row>
                <Row label="Needed by">{req.neededBy ? formatDateTime(req.neededBy) : "—"}</Row>
                {req.rejectionReason && <Row label="Rejection">{req.rejectionReason}</Row>}
              </CardContent>
            </Card>

            <Card className="lg:col-span-2">
              <CardHeader><CardTitle>Status timeline</CardTitle></CardHeader>
              <CardContent>
                <ol className="relative space-y-4 border-l pl-6">
                  {timeline?.map((t, i) => (
                    <li key={i} className="relative">
                      <span className="absolute -left-[1.6rem] top-1 size-3 rounded-full bg-primary" />
                      <p className="text-sm font-medium">
                        {t.fromStatus ? `${t.fromStatus} → ` : ""}{t.toStatus}
                      </p>
                      <p className="text-xs text-muted-foreground">{formatDateTime(t.at)}</p>
                      {t.note && <p className="text-xs text-muted-foreground">{t.note}</p>}
                    </li>
                  ))}
                </ol>
              </CardContent>
            </Card>
          </div>
        </>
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
