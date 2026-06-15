import { useEffect, useState } from "react";
import {
  ResponsiveContainer, LineChart, Line, BarChart, Bar, PieChart, Pie, Cell,
  ComposedChart, Area, XAxis, YAxis, CartesianGrid, Tooltip, Legend,
} from "recharts";
import { chartColors } from "@/lib/chartTheme";
import { useTheme } from "@/app/providers/ThemeProvider";

// One hook so every chart re-reads CSS variables when the theme flips
// (design-system §6: charts re-theme live).
function useChartColors() {
  const { resolved } = useTheme();
  const [colors, setColors] = useState(() => chartColors());
  useEffect(() => setColors(chartColors()), [resolved]);
  return colors;
}

const AXIS = { fontSize: 12 };

export function LineSeries({ data, x, lines, height = 260 }: {
  data: Record<string, unknown>[];
  x: string;
  lines: { key: string; label: string; color: string }[];
  height?: number;
}) {
  const c = useChartColors();
  return (
    <ResponsiveContainer width="100%" height={height}>
      <LineChart data={data} margin={{ top: 8, right: 8, bottom: 0, left: -16 }}>
        <CartesianGrid stroke={c.grid} strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey={x} tick={{ fill: c.axis, ...AXIS }} stroke={c.grid} />
        <YAxis tick={{ fill: c.axis, ...AXIS }} stroke={c.grid} />
        <Tooltip contentStyle={{ background: c.tooltipBg, border: `1px solid ${c.grid}`, borderRadius: 8, color: c.tooltipText }} />
        <Legend wrapperStyle={{ fontSize: 12 }} />
        {lines.map((l) => (
          <Line key={l.key} type="monotone" dataKey={l.key} name={l.label} stroke={l.color} strokeWidth={2} dot={false} />
        ))}
      </LineChart>
    </ResponsiveContainer>
  );
}

export function BarSeries({ data, x, bars, height = 260 }: {
  data: Record<string, unknown>[];
  x: string;
  bars: { key: string; label: string; color: string }[];
  height?: number;
}) {
  const c = useChartColors();
  return (
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 8, right: 8, bottom: 0, left: -16 }}>
        <CartesianGrid stroke={c.grid} strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey={x} tick={{ fill: c.axis, ...AXIS }} stroke={c.grid} />
        <YAxis tick={{ fill: c.axis, ...AXIS }} stroke={c.grid} />
        <Tooltip contentStyle={{ background: c.tooltipBg, border: `1px solid ${c.grid}`, borderRadius: 8, color: c.tooltipText }} />
        <Legend wrapperStyle={{ fontSize: 12 }} />
        {bars.map((b) => <Bar key={b.key} dataKey={b.key} name={b.label} fill={b.color} radius={[3, 3, 0, 0]} />)}
      </BarChart>
    </ResponsiveContainer>
  );
}

export function DonutChart({ data, height = 260 }: {
  data: { name: string; value: number; color: string }[];
  height?: number;
}) {
  const c = useChartColors();
  return (
    <ResponsiveContainer width="100%" height={height}>
      <PieChart>
        <Pie data={data} dataKey="value" nameKey="name" innerRadius="55%" outerRadius="80%" paddingAngle={2}>
          {data.map((d, i) => <Cell key={i} fill={d.color} />)}
        </Pie>
        <Tooltip contentStyle={{ background: c.tooltipBg, border: `1px solid ${c.grid}`, borderRadius: 8, color: c.tooltipText }} />
        <Legend wrapperStyle={{ fontSize: 12 }} />
      </PieChart>
    </ResponsiveContainer>
  );
}

/** Forecast chart: history + dashed forecast + confidence band (design-system §6). */
export function ForecastChart({ data, height = 280 }: {
  data: { period: string; actual?: number | null; forecast?: number | null; lower?: number | null; upper?: number | null }[];
  height?: number;
}) {
  const c = useChartColors();
  return (
    <ResponsiveContainer width="100%" height={height}>
      <ComposedChart data={data} margin={{ top: 8, right: 8, bottom: 0, left: -16 }}>
        <CartesianGrid stroke={c.grid} strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey="period" tick={{ fill: c.axis, ...AXIS }} stroke={c.grid} />
        <YAxis tick={{ fill: c.axis, ...AXIS }} stroke={c.grid} />
        <Tooltip contentStyle={{ background: c.tooltipBg, border: `1px solid ${c.grid}`, borderRadius: 8, color: c.tooltipText }} />
        <Area dataKey="upper" stroke="none" fill={c.info} fillOpacity={0.12} name="upper" />
        <Area dataKey="lower" stroke="none" fill={c.tooltipBg} fillOpacity={1} name="lower" />
        <Line dataKey="actual" stroke={c.primary} strokeWidth={2} dot={false} name="history" />
        <Line dataKey="forecast" stroke={c.info} strokeWidth={2} strokeDasharray="5 4" dot={false} name="forecast" />
      </ComposedChart>
    </ResponsiveContainer>
  );
}
