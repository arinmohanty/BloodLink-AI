import type { BloodGroup } from "@/types/api";
import { GROUP_COLOR } from "@/lib/compatibility";
import { cn } from "@/lib/utils";

// color + label always together (a11y: never color alone). Optional count for
// inventory grids.
export function BloodGroupChip({
  group,
  count,
  className,
}: {
  group: BloodGroup;
  count?: number;
  className?: string;
}) {
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-semibold tabular-nums",
        className,
      )}
      style={{ backgroundColor: `${GROUP_COLOR[group]}1a`, color: GROUP_COLOR[group] }}
    >
      <span className="size-2 rounded-full" style={{ backgroundColor: GROUP_COLOR[group] }} aria-hidden />
      {group}
      {count !== undefined && <span className="font-bold">· {count}</span>}
    </span>
  );
}
