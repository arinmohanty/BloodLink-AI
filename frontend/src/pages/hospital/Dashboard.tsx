import { Link } from "react-router-dom";
import { ClipboardList, Clock, CheckCircle2 } from "lucide-react";
import { useRequests } from "@/features/requests/api";
import { KpiCard } from "@/components/shared/KpiCard";
import { PageHeader } from "@/components/shared/PageHeader";
import { Button } from "@/components/ui/button";

export function HospitalDashboard() {
  const { data, isLoading } = useRequests({ page: 0 });
  const rows = data?.content ?? [];
  const open = rows.filter((r) => ["PENDING", "APPROVED", "PARTIALLY_FULFILLED"].includes(r.status)).length;
  const fulfilled = rows.filter((r) => r.status === "FULFILLED").length;

  return (
    <div>
      <PageHeader
        title="Hospital dashboard"
        description="Your blood requests and fulfillment at a glance."
        action={<Button asChild><Link to="/hospital/requests">View requests</Link></Button>}
      />
      <div className="grid gap-4 sm:grid-cols-3">
        <KpiCard label="Open requests" value={open} loading={isLoading} icon={<ClipboardList className="size-5" />} />
        <KpiCard label="Fulfilled (recent)" value={fulfilled} loading={isLoading} tone="success" icon={<CheckCircle2 className="size-5" />} />
        <KpiCard label="Awaiting approval" value={rows.filter((r) => r.status === "PENDING").length} loading={isLoading} icon={<Clock className="size-5" />} />
      </div>
    </div>
  );
}
