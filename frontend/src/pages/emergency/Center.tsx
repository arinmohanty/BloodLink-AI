import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Siren, Zap, AlertTriangle } from "lucide-react";
import { useRequests } from "@/features/requests/api";
import { useMatchDonors, useSendWave } from "@/features/emergency/api";
import { useWebSocket } from "@/app/providers/WebSocketProvider";
import { topics } from "@/lib/ws";
import type { BloodRequestView, MatchedDonor } from "@/types/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { LiveIndicator } from "@/components/shared/LiveIndicator";
import { Card, CardContent } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { distance, percent } from "@/lib/format";

export function EmergencyCenter() {
  const { connected, subscribe } = useWebSocket();
  const qc = useQueryClient();
  const { data } = useRequests({ status: undefined, page: 0 });
  const [selected, setSelected] = useState<BloodRequestView | null>(null);

  // Live board: re-pull open requests whenever the emergency topic fires.
  useEffect(() => {
    if (!connected) return;
    return subscribe(topics.emergencyBoard, () => qc.invalidateQueries({ queryKey: ["requests"] }));
  }, [connected, subscribe, qc]);

  const critical = (data?.content ?? []).filter(
    (r) => r.priority === "CRITICAL" && !["FULFILLED", "CANCELLED", "REJECTED"].includes(r.status),
  );

  return (
    <div>
      <PageHeader
        title="Emergency response center"
        description="Live critical requests, AI donor matching and alert waves."
        action={<LiveIndicator connected={connected} />}
      />

      <div className="grid gap-6 lg:grid-cols-[1fr_1.4fr]">
        {/* Live queue */}
        <div className="space-y-3">
          <h2 className="flex items-center gap-2 text-sm font-medium text-muted-foreground">
            <Siren className="size-4 text-danger" /> Open critical requests ({critical.length})
          </h2>
          {critical.length === 0 && (
            <Card><CardContent className="py-8 text-center text-sm text-muted-foreground">No open emergencies.</CardContent></Card>
          )}
          {critical.map((r) => (
            <button key={r.id} onClick={() => setSelected(r)} className="w-full text-left">
              <Card className={selected?.id === r.id ? "border-primary" : ""}>
                <CardContent className="flex items-center justify-between p-4">
                  <div className="space-y-1">
                    <div className="flex items-center gap-2">
                      <BloodGroupChip group={r.bloodGroup} count={r.unitsRequested} />
                      <StatusBadge status={r.status} />
                    </div>
                    <p className="font-mono text-xs text-muted-foreground">{r.trackingCode}</p>
                  </div>
                  <Button size="sm" variant="outline">Match ▸</Button>
                </CardContent>
              </Card>
            </button>
          ))}
        </div>

        {/* Detail / matching panel */}
        <div>
          {selected ? <MatchPanel request={selected} /> : (
            <Card><CardContent className="py-16 text-center text-sm text-muted-foreground">
              Select a request to run AI donor matching.
            </CardContent></Card>
          )}
        </div>
      </div>
    </div>
  );
}

function MatchPanel({ request }: { request: BloodRequestView }) {
  const match = useMatchDonors();
  const sendWave = useSendWave();
  const [donors, setDonors] = useState<MatchedDonor[]>([]);
  const [degraded, setDegraded] = useState(false);
  const [selected, setSelected] = useState<Set<string>>(new Set());

  // Operator location would come from the request's hospital; demo uses Bhubaneswar.
  const runMatch = async () => {
    const res = await match.mutateAsync({ requestId: request.id, lat: 20.29, lng: 85.84, limit: 20 });
    setDonors(res.donors);
    setDegraded(res.degraded);
    setSelected(new Set());
  };

  const toggle = (id: string) => {
    const next = new Set(selected);
    next.has(id) ? next.delete(id) : next.add(id);
    setSelected(next);
  };

  return (
    <Card>
      <CardContent className="space-y-4 p-5">
        <div className="flex items-center justify-between">
          <div>
            <p className="font-mono text-sm">{request.trackingCode}</p>
            <p className="text-sm text-muted-foreground">{request.unitsRequested} units {request.bloodGroup}</p>
          </div>
          <Button onClick={runMatch} disabled={match.isPending}>
            <Zap className="size-4" /> {match.isPending ? "Matching…" : "Run AI match"}
          </Button>
        </div>

        {degraded && (
          <p className="flex items-center gap-2 rounded-md border border-warning/40 bg-warning/5 p-2 text-xs text-warning">
            <AlertTriangle className="size-4" /> Rule-based ranking (AI service offline). Scores remain explainable.
          </p>
        )}

        {donors.length > 0 && (
          <>
            <div className="max-h-96 space-y-2 overflow-y-auto">
              {donors.map((d) => (
                <label key={d.donorId} className="block cursor-pointer rounded-md border p-3">
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-2">
                      <input type="checkbox" className="size-4 accent-[hsl(var(--primary))]"
                        checked={selected.has(d.donorId)} onChange={() => toggle(d.donorId)} />
                      <span className="font-medium">{d.displayName}</span>
                      <BloodGroupChip group={d.bloodGroup} />
                    </span>
                    <span className="text-sm font-semibold tabular-nums">score {d.totalScore.toFixed(2)}</span>
                  </div>
                  <div className="mt-2 grid grid-cols-2 gap-1.5 text-xs text-muted-foreground sm:grid-cols-4">
                    <Factor label="distance" value={distance(d.distanceKm)} />
                    <Factor label="last donated" value={d.daysSinceLastDonation == null ? "never" : `${d.daysSinceLastDonation}d`} />
                    <Factor label="response rate" value={percent(d.historicalResponseRate)} />
                    <Factor label="AI prob" value={d.predictedResponseProb == null ? "—" : percent(d.predictedResponseProb)} />
                  </div>
                </label>
              ))}
            </div>
            <Button className="w-full" disabled={selected.size === 0 || sendWave.isPending}
              onClick={() => sendWave.mutate({ requestId: request.id, donorIds: [...selected] }, { onSuccess: () => setSelected(new Set()) })}>
              <Siren className="size-4" /> {sendWave.isPending ? "Sending…" : `Send alert wave to ${selected.size} donor(s)`}
            </Button>
          </>
        )}
      </CardContent>
    </Card>
  );
}

function Factor({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded bg-muted/50 px-2 py-1">
      <p className="text-[10px] uppercase tracking-wide">{label}</p>
      <p className="font-medium text-foreground">{value}</p>
    </div>
  );
}
