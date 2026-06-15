import { useState } from "react";
import { Users, UserCheck, Droplets, Building2, Siren, Lightbulb } from "lucide-react";
import {
  useExecutiveAnalytics, useInventoryAnalytics, useDemandSupply,
  useEmergencyAnalytics, useDonorBehavior,
} from "@/features/analytics/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { ChartCard } from "@/components/shared/ChartCard";
import { KpiCard } from "@/components/shared/KpiCard";
import { Card, CardContent } from "@/components/ui/card";
import { Tabs, TabsList, TabsTrigger, TabsContent } from "@/components/ui/tabs";
import { Select } from "@/components/ui/select";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { LineSeries, BarSeries, DonutChart } from "@/components/shared/charts";
import { EmptyState } from "@/components/shared/states";

const STATUS_COLOR: Record<string, string> = {
  AVAILABLE: "#16a34a", RESERVED: "#0ea5e9", TESTING: "#0284c7",
  DISTRIBUTED: "#64748b", EXPIRED: "#dc2626", DISCARDED: "#b91c1c", COLLECTED: "#94a3b8",
};

export function Analytics() {
  return (
    <div>
      <PageHeader title="Analytics center" description="Operational and strategic insight across the platform." />
      <Tabs defaultValue="executive">
        <TabsList className="flex-wrap">
          <TabsTrigger value="executive">Executive</TabsTrigger>
          <TabsTrigger value="inventory">Inventory</TabsTrigger>
          <TabsTrigger value="demand">Demand vs Supply</TabsTrigger>
          <TabsTrigger value="emergency">Emergency</TabsTrigger>
          <TabsTrigger value="donors">Donor Behavior</TabsTrigger>
        </TabsList>
        <TabsContent value="executive"><ExecutiveTab /></TabsContent>
        <TabsContent value="inventory"><InventoryTab /></TabsContent>
        <TabsContent value="demand"><DemandTab /></TabsContent>
        <TabsContent value="emergency"><EmergencyTab /></TabsContent>
        <TabsContent value="donors"><DonorTab /></TabsContent>
      </Tabs>
    </div>
  );
}

function ExecutiveTab() {
  const { data, isLoading } = useExecutiveAnalytics();
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard label="Total donors" value={data?.totalDonors ?? 0} loading={isLoading} icon={<Users className="size-5" />} />
        <KpiCard label="Active donors" value={data?.activeDonors ?? 0} loading={isLoading} icon={<UserCheck className="size-5" />} />
        <KpiCard label="Units available" value={data?.unitsAvailable ?? 0} loading={isLoading} icon={<Droplets className="size-5" />} />
        <KpiCard label="Hospitals" value={data?.hospitalsConnected ?? 0} loading={isLoading} icon={<Building2 className="size-5" />} />
        <KpiCard label="Emergencies (7d)" value={data?.emergencyRequests7d ?? 0} loading={isLoading} tone="warning" icon={<Siren className="size-5" />} />
        <KpiCard label="Critical groups" value={data?.criticalGroups?.length ?? 0} hint={data?.criticalGroups?.join(", ") || "none"} loading={isLoading} tone={data && data.criticalGroups.length ? "danger" : "default"} />
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <ChartCard title="Demand vs supply (90 days)" summary="Overlaid demand and supply totals over the last 90 days.">
            <LineSeries data={data?.demandSupply ?? []} x="period"
              lines={[{ key: "demand", label: "Demand", color: "#dc2626" }, { key: "supply", label: "Supply", color: "#16a34a" }]} />
          </ChartCard>
        </div>
        <Card>
          <CardContent className="space-y-3 p-5">
            <h3 className="flex items-center gap-2 font-semibold"><Lightbulb className="size-5 text-warning" /> AI recommendations</h3>
            {(data?.recommendations ?? []).map((r) => (
              <div key={r.id} className="rounded-md border p-3 text-sm">
                <StatusBadge status={r.severity === "INFO" ? "ROUTINE" : r.severity} className="mb-1" />
                <p className="text-muted-foreground">{r.text}</p>
              </div>
            ))}
            {!isLoading && (data?.recommendations?.length ?? 0) === 0 && (
              <p className="text-sm text-muted-foreground">No recommendations right now.</p>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}

function InventoryTab() {
  const { data } = useInventoryAnalytics();
  const donut = (data?.statusBreakdown ?? []).map((s) => ({
    name: s.status, value: s.count, color: STATUS_COLOR[s.status] ?? "#94a3b8",
  }));
  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <ChartCard title="Stock by group" summary="Available, reserved and expiring-soon units per blood group.">
        <BarSeries data={data?.byGroup ?? []} x="group"
          bars={[
            { key: "available", label: "Available", color: "#16a34a" },
            { key: "reserved", label: "Reserved", color: "#0ea5e9" },
            { key: "expiringSoon", label: "Expiring ≤7d", color: "#d97706" },
          ]} />
      </ChartCard>
      <ChartCard title="Status breakdown" summary="Distribution of all units across lifecycle statuses.">
        {donut.length ? <DonutChart data={donut} /> : <EmptyState title="No inventory data" />}
      </ChartCard>
      <div className="lg:col-span-2">
        <ChartCard title="Weekly flow" summary="Units collected, distributed and expired per week.">
          <BarSeries data={data?.weeklyFlow ?? []} x="week"
            bars={[
              { key: "collected", label: "Collected", color: "#16a34a" },
              { key: "distributed", label: "Distributed", color: "#0ea5e9" },
              { key: "expired", label: "Expired", color: "#dc2626" },
            ]} />
        </ChartCard>
      </div>
    </div>
  );
}

function DemandTab() {
  const [granularity, setGranularity] = useState("weekly");
  const { data } = useDemandSupply(granularity);
  return (
    <div className="space-y-4">
      <Select className="w-40" value={granularity} onChange={(e) => setGranularity(e.target.value)}>
        {["daily", "weekly", "monthly", "yearly"].map((g) => <option key={g} value={g}>{g}</option>)}
      </Select>
      <ChartCard title={`Demand vs supply (${granularity})`} summary="Overlaid demand and supply with gap highlighting."
        updatedAt={data ? "just now" : undefined}>
        <LineSeries data={data?.series ?? []} x="period"
          lines={[{ key: "demand", label: "Demand", color: "#dc2626" }, { key: "supply", label: "Supply", color: "#16a34a" }]} height={320} />
      </ChartCard>
      {data?.insight && <Card><CardContent className="p-4 text-sm text-muted-foreground">{data.insight}</CardContent></Card>}
    </div>
  );
}

function EmergencyTab() {
  const { data, isLoading } = useEmergencyAnalytics();
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-3">
        <KpiCard label="Match rate" value={`${data?.matchRatePct ?? 0}%`} loading={isLoading} tone="success" />
        <KpiCard label="Success rate" value={`${data?.successRatePct ?? 0}%`} loading={isLoading} tone="success" />
        <KpiCard label="Avg fulfillment" value={`${data?.avgFulfillmentHours ?? 0}h`} loading={isLoading} />
      </div>
      <div className="grid gap-6 lg:grid-cols-2">
        <ChartCard title="Funnel" summary="Emergency requests progressing from created to fulfilled.">
          <BarSeries data={data?.funnel ?? []} x="stage" bars={[{ key: "count", label: "Requests", color: "#dc2626" }]} />
        </ChartCard>
        <ChartCard title="Created vs fulfilled (daily)" summary="Daily created and fulfilled emergency requests.">
          <LineSeries data={data?.trend ?? []} x="day"
            lines={[{ key: "created", label: "Created", color: "#dc2626" }, { key: "fulfilled", label: "Fulfilled", color: "#16a34a" }]} />
        </ChartCard>
      </div>
    </div>
  );
}

function DonorTab() {
  const { data, isLoading } = useDonorBehavior();
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-3">
        <KpiCard label="Active donors" value={data?.activeDonors ?? 0} loading={isLoading} tone="success" />
        <KpiCard label="Inactive donors" value={data?.inactiveDonors ?? 0} loading={isLoading} tone="warning" />
        <KpiCard label="Retention rate" value={`${data?.retentionRatePct ?? 0}%`} loading={isLoading} />
      </div>
      <div className="grid gap-6 lg:grid-cols-2">
        <ChartCard title="Donation frequency" summary="Donors grouped by lifetime donation count.">
          <BarSeries data={data?.frequencyBuckets ?? []} x="bucket" bars={[{ key: "count", label: "Donors", color: "#7c3aed" }]} />
        </ChartCard>
        <Card>
          <CardContent className="p-5">
            <h3 className="mb-3 font-semibold">Lapsing donors (re-engage)</h3>
            <ul className="space-y-2 text-sm">
              {(data?.lapsing ?? []).map((d) => (
                <li key={d.donorId} className="flex items-center justify-between rounded-md border p-2">
                  <span>{d.name}</span>
                  <span className="text-xs text-muted-foreground">{d.lastDonation ?? "never"}</span>
                </li>
              ))}
              {!isLoading && (data?.lapsing?.length ?? 0) === 0 && <li className="text-muted-foreground">No lapsing donors 🎉</li>}
            </ul>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
