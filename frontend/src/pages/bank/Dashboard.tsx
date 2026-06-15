import { Link } from "react-router-dom";
import { Warehouse, AlertTriangle, ClipboardList } from "lucide-react";
import { useInventorySummary } from "@/features/inventory/api";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { BloodGroup } from "@/types/api";
import { KpiCard } from "@/components/shared/KpiCard";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { PageHeader } from "@/components/shared/PageHeader";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";

export function BankDashboard() {
  const { data: summary, isLoading } = useInventorySummary();

  const available = (g: BloodGroup) => summary?.countsByGroupAndStatus[g]?.["AVAILABLE"] ?? 0;
  const totalAvailable = ALL_GROUPS.reduce((sum, g) => sum + available(g), 0);

  return (
    <div>
      <PageHeader
        title="Blood bank dashboard"
        description="Stock, expiry and incoming requests at a glance."
        action={<Button asChild><Link to="/bank/collections">Record collection</Link></Button>}
      />

      <div className="mb-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <KpiCard label="Units available" value={totalAvailable} loading={isLoading} icon={<Warehouse className="size-5" />} />
        <KpiCard label="Expiring ≤ 7 days" value={summary?.expiringWithin7Days ?? 0} loading={isLoading}
          tone={(summary?.expiringWithin7Days ?? 0) > 0 ? "warning" : "default"} icon={<AlertTriangle className="size-5" />} />
        <KpiCard label="Open request inbox" value="—" hint="see Requests" icon={<ClipboardList className="size-5" />} />
      </div>

      <Card>
        <CardHeader><CardTitle>Stock by blood group</CardTitle></CardHeader>
        <CardContent>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {ALL_GROUPS.map((g) => {
              const count = available(g);
              const low = count <= 5;
              return (
                <div key={g} className={`rounded-md border p-3 ${low ? "border-warning/50 bg-warning/5" : ""}`}>
                  <BloodGroupChip group={g} count={count} />
                  <div className="mt-2 h-1.5 w-full rounded-full bg-muted">
                    <div className={`h-1.5 rounded-full ${low ? "bg-warning" : "bg-success"}`}
                      style={{ width: `${Math.min(100, count * 5)}%` }} />
                  </div>
                  {low && <p className="mt-1 text-xs text-warning">low stock</p>}
                </div>
              );
            })}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
