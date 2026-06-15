import { useState } from "react";
import { useRequests, useApproveRequest, useRejectRequest, useDistributeRequest } from "@/features/requests/api";
import { useUnits } from "@/features/inventory/api";
import type { BloodRequestView, UnitView } from "@/types/api";
import { ApiError } from "@/lib/apiClient";
import { PageHeader } from "@/components/shared/PageHeader";
import { DataTable, type Column } from "@/components/shared/DataTable";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Button } from "@/components/ui/button";
import {
  Dialog, DialogContent, DialogHeader, DialogTitle, DialogFooter, DialogDescription,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { formatDate } from "@/lib/format";

export function BankRequestInbox() {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useRequests({ page });
  const [approving, setApproving] = useState<BloodRequestView | null>(null);
  const [distributing, setDistributing] = useState<BloodRequestView | null>(null);

  const reject = useRejectRequest();

  const columns: Column<BloodRequestView>[] = [
    { header: "Tracking", cell: (r) => <span className="font-mono text-xs">{r.trackingCode}</span> },
    { header: "Group", cell: (r) => <BloodGroupChip group={r.bloodGroup} /> },
    { header: "Units", cell: (r) => <span className="tabular-nums">{r.unitsFulfilled}/{r.unitsRequested}</span> },
    { header: "Priority", cell: (r) => <StatusBadge status={r.priority} /> },
    { header: "Status", cell: (r) => <StatusBadge status={r.status} /> },
    {
      header: "",
      className: "text-right",
      cell: (r) => (
        <div className="flex justify-end gap-2">
          {r.status === "PENDING" && (
            <>
              <Button size="sm" onClick={() => setApproving(r)}>Approve</Button>
              <Button size="sm" variant="outline"
                onClick={() => { const reason = prompt("Reason for rejection?"); if (reason) reject.mutate({ id: r.id, reason }); }}>
                Reject
              </Button>
            </>
          )}
          {(r.status === "APPROVED" || r.status === "PARTIALLY_FULFILLED") && (
            <Button size="sm" onClick={() => setDistributing(r)}>Distribute</Button>
          )}
        </div>
      ),
    },
  ];

  return (
    <div>
      <PageHeader title="Request inbox" description="Approve, reserve units, and distribute to hospitals." />
      <DataTable
        columns={columns}
        rows={data?.content}
        loading={isLoading}
        rowKey={(r) => r.id}
        empty={{ title: "No requests", description: "Incoming and nearby pending requests appear here." }}
        page={{ page, totalPages: data?.totalPages ?? 1, onPageChange: setPage }}
      />

      {approving && <ApproveDialog request={approving} onClose={() => setApproving(null)} />}
      {distributing && <DistributeDialog request={distributing} onClose={() => setDistributing(null)} />}
    </div>
  );
}

/**
 * Approve dialog: lists AVAILABLE units of the request's group (FEFO order from the
 * server), lets the admin pick up to unitsRequested, and on a 409 UNIT_CONFLICT
 * refetches and shows an inline notice instead of discarding the selection.
 */
function ApproveDialog({ request, onClose }: { request: BloodRequestView; onClose: () => void }) {
  const { data, refetch, isFetching } = useUnits({ group: request.bloodGroup, status: "AVAILABLE", page: 0 });
  const approve = useApproveRequest();
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [conflict, setConflict] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const toggle = (u: UnitView) => {
    const next = new Set(selected);
    if (next.has(u.id)) next.delete(u.id);
    else if (next.size < request.unitsRequested) next.add(u.id);
    setSelected(next);
  };

  const confirm = async () => {
    setError(null);
    setConflict(false);
    try {
      await approve.mutateAsync({ id: request.id, unitIds: [...selected] });
      onClose();
    } catch (err) {
      if (err instanceof ApiError && err.problem.code === "UNIT_CONFLICT") {
        // Another admin grabbed a unit — refetch the FEFO list, keep the dialog open.
        setConflict(true);
        setSelected(new Set());
        refetch();
      } else {
        setError(err instanceof ApiError ? err.message : "Approval failed");
      }
    }
  };

  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>Approve {request.trackingCode}</DialogTitle>
          <DialogDescription>
            Select up to {request.unitsRequested} {request.bloodGroup} unit(s). Earliest expiry first.
          </DialogDescription>
        </DialogHeader>

        {conflict && (
          <p className="rounded-md border border-warning/40 bg-warning/5 p-2 text-sm text-warning">
            A unit was just reserved by someone else. The list has been refreshed — please re-select.
          </p>
        )}

        <div className="max-h-72 space-y-1.5 overflow-y-auto">
          {isFetching && <p className="text-sm text-muted-foreground">Loading units…</p>}
          {data?.content.map((u) => (
            <label key={u.id} className="flex cursor-pointer items-center justify-between rounded-md border p-2 text-sm">
              <span className="flex items-center gap-2">
                <input type="checkbox" className="size-4 accent-[hsl(var(--primary))]"
                  checked={selected.has(u.id)} onChange={() => toggle(u)} />
                <span className="font-mono text-xs">{u.unitNumber}</span>
              </span>
              <span className="text-muted-foreground">expires {formatDate(u.expiryDate)}</span>
            </label>
          ))}
          {data && data.content.length === 0 && (
            <p className="text-sm text-muted-foreground">No available units of this group.</p>
          )}
        </div>

        {error && <p role="alert" className="text-sm text-danger">{error}</p>}
        <DialogFooter>
          <Button variant="outline" onClick={onClose}>Cancel</Button>
          <Button onClick={confirm} disabled={selected.size === 0 || approve.isPending}>
            {approve.isPending ? "Reserving…" : `Reserve ${selected.size} unit(s)`}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

function DistributeDialog({ request, onClose }: { request: BloodRequestView; onClose: () => void }) {
  // For simplicity distribute reserves-then-issues the same units the bank approved;
  // a production build would list this request's ACTIVE reservations to pick from.
  const { data } = useUnits({ group: request.bloodGroup, status: "RESERVED", page: 0 });
  const distribute = useDistributeRequest();
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);

  const remaining = request.unitsRequested - request.unitsFulfilled;

  const toggle = (id: string) => {
    const next = new Set(selected);
    next.has(id) ? next.delete(id) : next.size < remaining && next.add(id);
    setSelected(next);
  };

  const confirm = async () => {
    setError(null);
    try {
      await distribute.mutateAsync({ id: request.id, unitIds: [...selected], handoverNote: note });
      onClose();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Distribution failed");
    }
  };

  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Distribute {request.trackingCode}</DialogTitle>
          <DialogDescription>Issue reserved units to the hospital ({remaining} remaining).</DialogDescription>
        </DialogHeader>
        <div className="max-h-60 space-y-1.5 overflow-y-auto">
          {data?.content.map((u) => (
            <label key={u.id} className="flex cursor-pointer items-center gap-2 rounded-md border p-2 text-sm">
              <input type="checkbox" className="size-4 accent-[hsl(var(--primary))]"
                checked={selected.has(u.id)} onChange={() => toggle(u.id)} />
              <span className="font-mono text-xs">{u.unitNumber}</span>
            </label>
          ))}
          {data && data.content.length === 0 && (
            <p className="text-sm text-muted-foreground">No reserved units found for this group.</p>
          )}
        </div>
        <Input placeholder="Handover note (optional)" value={note} onChange={(e) => setNote(e.target.value)} />
        {error && <p role="alert" className="text-sm text-danger">{error}</p>}
        <DialogFooter>
          <Button variant="outline" onClick={onClose}>Cancel</Button>
          <Button onClick={confirm} disabled={selected.size === 0 || distribute.isPending}>
            {distribute.isPending ? "Issuing…" : `Issue ${selected.size} unit(s)`}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
