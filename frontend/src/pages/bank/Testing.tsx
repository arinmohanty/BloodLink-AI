import { useState } from "react";
import { useUnits, useSubmitTestResults } from "@/features/inventory/api";
import type { UnitView } from "@/types/api";
import { ApiError } from "@/lib/apiClient";
import { PageHeader } from "@/components/shared/PageHeader";
import { DataTable, type Column } from "@/components/shared/DataTable";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Button } from "@/components/ui/button";
import {
  Dialog, DialogContent, DialogHeader, DialogTitle, DialogFooter, DialogDescription,
} from "@/components/ui/dialog";
import { formatDate } from "@/lib/format";

const SCREENS = ["HIV", "HBV", "HCV", "SYPHILIS", "MALARIA"] as const;

// Units in TESTING → submit all required screens together. All-pass clears the unit
// to AVAILABLE (expiry set server-side); any fail discards it with a reason.
export function BankTesting() {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useUnits({ status: "TESTING", page });
  const submit = useSubmitTestResults();
  const [active, setActive] = useState<UnitView | null>(null);
  const [results, setResults] = useState<Record<string, "PASS" | "FAIL">>({});
  const [error, setError] = useState<string | null>(null);

  const openDialog = (u: UnitView) => {
    setActive(u);
    setResults(Object.fromEntries(SCREENS.map((s) => [s, "PASS"])));
    setError(null);
  };

  const confirm = async () => {
    if (!active) return;
    setError(null);
    try {
      await submit.mutateAsync({
        unitId: active.id,
        results: SCREENS.map((s) => ({ testType: s, result: results[s] })),
      });
      setActive(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Could not submit results");
    }
  };

  const columns: Column<UnitView>[] = [
    { header: "Unit #", cell: (u) => <span className="font-mono text-xs">{u.unitNumber}</span> },
    { header: "Group", cell: (u) => <BloodGroupChip group={u.bloodGroup} /> },
    { header: "Component", cell: (u) => <span className="text-sm">{u.component.replace("_", " ")}</span> },
    { header: "Collected", cell: (u) => formatDate(u.collectedOn) },
    { header: "", className: "text-right", cell: (u) => <Button size="sm" onClick={() => openDialog(u)}>Enter results</Button> },
  ];

  const anyFail = Object.values(results).some((r) => r === "FAIL");

  return (
    <div>
      <PageHeader title="Testing" description="Units awaiting screening before entering inventory." />
      <DataTable
        columns={columns}
        rows={data?.content}
        loading={isLoading}
        rowKey={(u) => u.id}
        empty={{ title: "No units awaiting testing", description: "Collected units appear here for screening." }}
        page={{ page, totalPages: data?.totalPages ?? 1, onPageChange: setPage }}
      />

      <Dialog open={!!active} onOpenChange={(o) => !o && setActive(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Screen unit {active?.unitNumber}</DialogTitle>
            <DialogDescription>
              All screens must pass to clear the unit. Any failure discards it.
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-2">
            {SCREENS.map((s) => (
              <div key={s} className="flex items-center justify-between rounded-md border p-2">
                <span className="text-sm font-medium">{s}</span>
                <div className="flex gap-1">
                  {(["PASS", "FAIL"] as const).map((r) => (
                    <button key={r} onClick={() => setResults({ ...results, [s]: r })}
                      className={`rounded px-3 py-1 text-xs font-medium ${
                        results[s] === r
                          ? r === "PASS" ? "bg-success text-success-foreground" : "bg-danger text-danger-foreground"
                          : "bg-muted text-muted-foreground"
                      }`}>
                      {r}
                    </button>
                  ))}
                </div>
              </div>
            ))}
          </div>
          {anyFail && <p className="text-sm text-danger">⚠ This unit will be discarded (failed screening).</p>}
          {error && <p role="alert" className="text-sm text-danger">{error}</p>}
          <DialogFooter>
            <Button variant="outline" onClick={() => setActive(null)}>Cancel</Button>
            <Button variant={anyFail ? "destructive" : "default"} onClick={confirm} disabled={submit.isPending}>
              {submit.isPending ? "Submitting…" : anyFail ? "Discard unit" : "Clear to inventory"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
