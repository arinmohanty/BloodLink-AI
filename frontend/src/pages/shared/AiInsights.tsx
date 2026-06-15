import { useState } from "react";
import { Brain, AlertTriangle } from "lucide-react";
import { useAiInsights, useForecast } from "@/features/analytics/api";
import { ALL_GROUPS } from "@/lib/compatibility";
import type { BloodGroup } from "@/types/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { ChartCard } from "@/components/shared/ChartCard";
import { ForecastChart } from "@/components/shared/charts";
import { Card, CardContent } from "@/components/ui/card";
import { Select } from "@/components/ui/select";
import { StatusBadge } from "@/components/shared/StatusBadge";
import { BloodGroupChip } from "@/components/shared/BloodGroupChip";
import { Badge } from "@/components/ui/badge";

export function AiInsights() {
  const { data: insights, isLoading } = useAiInsights();
  const [group, setGroup] = useState<BloodGroup>("O-");
  const [horizon, setHorizon] = useState("WEEKLY");
  const { data: forecast } = useForecast(group, horizon);

  // Build the forecast chart series: champion model's points as "forecast",
  // with its confidence band. (History overlay would come from the demand series.)
  const champion = forecast?.models.find((m) => m.modelName === forecast.champion) ?? forecast?.models[0];
  const chartData = (champion?.points ?? []).map((p) => ({
    period: p.periodStart.slice(5),
    forecast: p.predictedUnits,
    lower: p.lowerBound,
    upper: p.upperBound,
    actual: null as number | null,
  }));

  return (
    <div>
      <PageHeader title="AI insights center" description="Forecasts, shortage risk and natural-language insights." />

      {/* Insight feed */}
      <Card className="mb-6">
        <CardContent className="space-y-3 p-5">
          <h3 className="flex items-center gap-2 font-semibold"><Brain className="size-5 text-primary" /> Insight feed</h3>
          {(insights?.insights ?? []).map((i) => (
            <div key={i.id} className="flex items-start gap-3 rounded-md border p-3">
              <StatusBadge status={i.severity === "INFO" ? "ROUTINE" : i.severity} />
              <div>
                <p className="text-sm font-medium">{i.title}</p>
                <p className="text-sm text-muted-foreground">{i.detail}</p>
              </div>
            </div>
          ))}
          {!isLoading && (insights?.insights?.length ?? 0) === 0 && (
            <p className="text-sm text-muted-foreground">No insights right now — inventory looks healthy.</p>
          )}
        </CardContent>
      </Card>

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Forecast */}
        <div className="lg:col-span-2 space-y-3">
          <div className="flex gap-3">
            <Select className="w-32" value={group} onChange={(e) => setGroup(e.target.value as BloodGroup)}>
              {ALL_GROUPS.map((g) => <option key={g} value={g}>{g}</option>)}
            </Select>
            <Select className="w-36" value={horizon} onChange={(e) => setHorizon(e.target.value)}>
              {["WEEKLY", "MONTHLY", "QUARTERLY"].map((h) => <option key={h} value={h}>{h}</option>)}
            </Select>
          </div>
          <ChartCard
            title={`Demand forecast — ${group}`}
            summary={`Predicted ${group} demand over the ${horizon.toLowerCase()} horizon with confidence band.`}
            action={champion && (
              <Badge variant="info">{forecast?.champion} · MAPE {champion.mape != null ? `${(champion.mape * 100).toFixed(1)}%` : "—"}</Badge>
            )}
          >
            <ForecastChart data={chartData} />
          </ChartCard>
          {forecast && forecast.models.length > 1 && (
            <Card><CardContent className="flex gap-6 p-4 text-sm">
              {forecast.models.map((m) => (
                <span key={m.modelName} className={m.modelName === forecast.champion ? "font-semibold" : "text-muted-foreground"}>
                  {m.modelName}: MAPE {m.mape != null ? `${(m.mape * 100).toFixed(1)}%` : "—"}
                  {m.modelName === forecast.champion && " (champion)"}
                </span>
              ))}
            </CardContent></Card>
          )}
        </div>

        {/* Shortage board */}
        <Card>
          <CardContent className="space-y-2 p-5">
            <h3 className="flex items-center gap-2 font-semibold"><AlertTriangle className="size-5 text-warning" /> Shortage board</h3>
            {(insights?.shortages ?? []).map((s) => (
              <div key={s.bloodGroup} className="flex items-center justify-between rounded-md border p-2">
                <BloodGroupChip group={s.bloodGroup} />
                <div className="flex items-center gap-2">
                  {s.daysUntilShortage != null && (
                    <span className="text-xs text-muted-foreground tabular-nums">~{s.daysUntilShortage}d</span>
                  )}
                  <StatusBadge status={s.riskLevel} />
                </div>
              </div>
            ))}
            {!isLoading && (insights?.shortages?.length ?? 0) === 0 && (
              <p className="text-sm text-muted-foreground">No shortage risks detected.</p>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
