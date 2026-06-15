import { useState } from "react";
import { useDonorAlerts, useRespondToAlert } from "@/features/donor/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { DataTable, type Column } from "@/components/shared/DataTable";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { Button } from "@/components/ui/button";
import { relativeTime } from "@/lib/format";
import type { DonorAlertView } from "@/features/donor/api";

export function DonorAlerts() {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useDonorAlerts(page);
  const respond = useRespondToAlert();

  const columns: Column<DonorAlertView>[] = [
    { header: "Received", cell: (a) => relativeTime(a.sentAt) },
    { header: "Status", cell: (a) => <StatusBadge status={a.response} /> },
    {
      header: "",
      className: "text-right",
      cell: (a) =>
        a.response === "PENDING" ? (
          <div className="flex justify-end gap-2">
            <Button size="sm" disabled={respond.isPending}
              onClick={() => respond.mutate({ alertId: a.alertId, response: "ACCEPTED" })}>
              Accept
            </Button>
            <Button size="sm" variant="outline" disabled={respond.isPending}
              onClick={() => respond.mutate({ alertId: a.alertId, response: "DECLINED" })}>
              Decline
            </Button>
          </div>
        ) : (
          <span className="text-sm text-muted-foreground">answered</span>
        ),
    },
  ];

  return (
    <div>
      <PageHeader title="Emergency alerts" description="Requests for your blood group near you. Your contact stays private." />
      <DataTable
        columns={columns}
        rows={data?.content}
        loading={isLoading}
        rowKey={(a) => a.alertId}
        empty={{ title: "No alerts yet", description: "You'll be notified here when a nearby patient needs your blood group." }}
        page={{ page, totalPages: data?.totalPages ?? 1, onPageChange: setPage }}
      />
    </div>
  );
}
