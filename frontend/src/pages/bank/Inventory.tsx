import { useState } from "react";
import { useUnits } from "@/features/inventory/api";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { BloodGroup, UnitStatus, UnitView } from "@/types/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { DataTable, type Column } from "@/components/shared/DataTable";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Select } from "@/components/ui/select";
import { formatDate } from "@/lib/format";

const STATUSES: UnitStatus[] = ["AVAILABLE", "RESERVED", "TESTING", "DISTRIBUTED", "EXPIRED", "DISCARDED"];

export function BankInventory() {
  const [group, setGroup] = useState<BloodGroup | "">("");
  const [status, setStatus] = useState<UnitStatus | "">("AVAILABLE");
  const [page, setPage] = useState(0);

  const { data, isLoading } = useUnits({
    group: group || undefined,
    status: status || undefined,
    page,
  });

  const isExpiringSoon = (u: UnitView) =>
    u.status === "AVAILABLE" && u.expiryDate != null &&
    new Date(u.expiryDate).getTime() - Date.now() < 7 * 86400_000;

  const columns: Column<UnitView>[] = [
    { header: "Unit #", cell: (u) => <span className="font-mono text-xs">{u.unitNumber}</span> },
    { header: "Group", cell: (u) => <BloodGroupChip group={u.bloodGroup} /> },
    { header: "Component", cell: (u) => <span className="text-sm">{u.component.replace("_", " ")}</span> },
    { header: "Status", cell: (u) => <StatusBadge status={u.status} /> },
    { header: "Collected", cell: (u) => formatDate(u.collectedOn) },
    {
      header: "Expiry",
      cell: (u) => (
        <span className={isExpiringSoon(u) ? "font-medium text-warning" : ""}>
          {formatDate(u.expiryDate)}
          {isExpiringSoon(u) && " ⚠"}
        </span>
      ),
    },
  ];

  return (
    <div>
      <PageHeader title="Inventory" description="Unit-level stock, FEFO-ordered (soonest expiry first)." />
      <div className="mb-4 flex flex-wrap gap-3">
        <Select className="w-40" value={group} onChange={(e) => { setGroup(e.target.value as BloodGroup | ""); setPage(0); }}>
          <option value="">All groups</option>
          {ALL_GROUPS.map((g) => <option key={g} value={g}>{g}</option>)}
        </Select>
        <Select className="w-44" value={status} onChange={(e) => { setStatus(e.target.value as UnitStatus | ""); setPage(0); }}>
          <option value="">All statuses</option>
          {STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
        </Select>
      </div>
      <DataTable
        columns={columns}
        rows={data?.content}
        loading={isLoading}
        rowKey={(u) => u.id}
        empty={{ title: "No units match", description: "Adjust the filters or record a collection." }}
        page={{ page, totalPages: data?.totalPages ?? 1, onPageChange: setPage }}
      />
    </div>
  );
}
