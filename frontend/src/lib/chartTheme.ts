// Reads CSS variables so Recharts re-themes live on dark/light toggle
// (design-system.md §6). Call inside components after mount.
export function chartColors() {
  const css = getComputedStyle(document.documentElement);
  const v = (name: string) => `hsl(${css.getPropertyValue(name).trim()})`;
  return {
    grid: v("--border"),
    axis: v("--muted-foreground"),
    primary: v("--primary"),
    success: v("--success"),
    warning: v("--warning"),
    danger: v("--danger"),
    info: v("--info"),
    tooltipBg: v("--card"),
    tooltipText: v("--card-foreground"),
  };
}
