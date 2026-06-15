import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useRequests, useCreateRequest, type CreateRequestInput } from "@/features/requests/api";
import { useWebSocketRequestSync } from "@/features/requests/useRequestSync";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { BloodComponent, BloodGroup, BloodRequestView, Priority } from "@/types/api";
import { ApiError } from "@/lib/apiClient";
import { PageHeader } from "@/components/shared/PageHeader";
import { DataTable, type Column } from "@/components/shared/DataTable";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { LiveIndicator } from "@/components/shared/LiveIndicator";
import { Button } from "@/components/ui/button";
import {
  Dialog, DialogContent, DialogHeader, DialogTitle, DialogFooter, DialogTrigger,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select } from "@/components/ui/select";
import { relativeTime } from "@/lib/format";

export function HospitalRequests() {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useRequests({ page });
  const connected = useWebSocketRequestSync();
  const navigate = useNavigate();

  const columns: Column<BloodRequestView>[] = [
    { header: "Tracking", cell: (r) => <span className="font-mono text-xs">{r.trackingCode}</span> },
    { header: "Group", cell: (r) => <BloodGroupChip group={r.bloodGroup} /> },
    { header: "Units", cell: (r) => <span className="tabular-nums">{r.unitsFulfilled}/{r.unitsRequested}</span> },
    { header: "Priority", cell: (r) => <StatusBadge status={r.priority} /> },
    { header: "Status", cell: (r) => <StatusBadge status={r.status} /> },
    { header: "Created", cell: (r) => relativeTime(r.createdAt) },
  ];

  return (
    <div>
      <PageHeader
        title="Blood requests"
        description="Raise and track requests across blood banks."
        action={<div className="flex items-center gap-3"><LiveIndicator connected={connected} /><NewRequestDialog /></div>}
      />
      <DataTable
        columns={columns}
        rows={data?.content}
        loading={isLoading}
        rowKey={(r) => r.id}
        onRowClick={(r) => navigate(`/hospital/requests/${r.id}`)}
        empty={{ title: "No requests yet", description: "Create your first blood request." }}
        page={{ page, totalPages: data?.totalPages ?? 1, onPageChange: setPage }}
      />
    </div>
  );
}

function NewRequestDialog() {
  const create = useCreateRequest();
  const [open, setOpen] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [form, setForm] = useState<CreateRequestInput>({
    bloodGroup: "O+" as BloodGroup, component: "WHOLE_BLOOD" as BloodComponent,
    unitsRequested: 1, priority: "ROUTINE" as Priority, neededBy: undefined, notes: "",
  });

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      await create.mutateAsync({ ...form, neededBy: form.neededBy || undefined });
      setOpen(false);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Could not create request");
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild><Button>+ New request</Button></DialogTrigger>
      <DialogContent>
        <DialogHeader><DialogTitle>New blood request</DialogTitle></DialogHeader>
        <form onSubmit={submit} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <Field label="Blood group">
              <Select value={form.bloodGroup} onChange={(e) => setForm({ ...form, bloodGroup: e.target.value as BloodGroup })}>
                {ALL_GROUPS.map((g) => <option key={g} value={g}>{g}</option>)}
              </Select>
            </Field>
            <Field label="Component">
              <Select value={form.component} onChange={(e) => setForm({ ...form, component: e.target.value as BloodComponent })}>
                {(["WHOLE_BLOOD", "RBC", "PLASMA", "PLATELETS"] as BloodComponent[]).map((c) => (
                  <option key={c} value={c}>{c.replace("_", " ")}</option>
                ))}
              </Select>
            </Field>
            <Field label="Units">
              <Input type="number" min={1} max={50} value={form.unitsRequested}
                onChange={(e) => setForm({ ...form, unitsRequested: +e.target.value })} />
            </Field>
            <Field label="Priority">
              <Select value={form.priority} onChange={(e) => setForm({ ...form, priority: e.target.value as Priority })}>
                {(["ROUTINE", "URGENT", "CRITICAL"] as Priority[]).map((p) => <option key={p} value={p}>{p}</option>)}
              </Select>
            </Field>
          </div>
          <Field label="Needed by (optional)">
            <Input type="datetime-local" value={form.neededBy ?? ""}
              onChange={(e) => setForm({ ...form, neededBy: e.target.value ? new Date(e.target.value).toISOString() : undefined })} />
          </Field>
          {form.priority === "CRITICAL" && (
            <p className="rounded-md bg-danger/10 p-2 text-xs text-danger">
              Critical requests immediately notify emergency operators and start AI donor matching.
            </p>
          )}
          {error && <p role="alert" className="text-sm text-danger">{error}</p>}
          <DialogFooter>
            <Button type="submit" disabled={create.isPending}>
              {create.isPending ? "Creating…" : "Create request"}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return <div className="space-y-1.5"><Label>{label}</Label>{children}</div>;
}
