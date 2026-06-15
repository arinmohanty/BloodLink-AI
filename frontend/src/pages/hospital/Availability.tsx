import { useState } from "react";
import { useAvailability } from "@/features/inventory/api";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { AvailabilityEntry } from "@/features/inventory/api";
import type { BloodGroup } from "@/types/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { DataTable, type Column } from "@/components/shared/DataTable";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Select } from "@/components/ui/select";
import { distance } from "@/lib/format";

// Cross-bank aggregate availability (counts only — unit serials stay with the bank).
export function Availability() {
  const [group, setGroup] = useState<BloodGroup | "">("");
  const { data, isLoading } = useAvailability({ group: group || undefined });

  const columns: Column<AvailabilityEntry>[] = [
    { header: "Blood bank", cell: (e) => <span className="font-medium">{e.bloodBankName}</span> },
    { header: "City", cell: (e) => e.city ?? "—" },
    { header: "Group", cell: (e) => <BloodGroupChip group={e.bloodGroup} /> },
    { header: "Component", cell: (e) => <span className="text-sm">{e.component.replace("_", " ")}</span> },
    { header: "Available", cell: (e) => <span className="font-semibold tabular-nums">{e.availableUnits}</span> },
    { header: "Distance", cell: (e) => distance(e.distanceKm) },
  ];

  return (
    <div>
      <PageHeader title="Cross-bank availability" description="Live aggregate stock across connected blood banks." />
      <div className="mb-4">
        <Select className="w-40" value={group} onChange={(e) => setGroup(e.target.value as BloodGroup | "")}>
          <option value="">All groups</option>
          {ALL_GROUPS.map((g) => <option key={g} value={g}>{g}</option>)}
        </Select>
      </div>
      <DataTable
        columns={columns}
        rows={data}
        loading={isLoading}
        rowKey={(e) => `${e.bloodBankId}-${e.bloodGroup}-${e.component}`}
        empty={{ title: "No stock found", description: "No available units match this filter right now." }}
      />
    </div>
  );
}
