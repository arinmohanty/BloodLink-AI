import { cn } from "@/lib/utils";

// ● live / ○ reconnecting — every WebSocket-fed view shows connection mode
// (wireframes.md cross-cutting rule 4).
export function LiveIndicator({ connected }: { connected: boolean }) {
  return (
    <span className="inline-flex items-center gap-1.5 text-xs text-muted-foreground" role="status">
      <span
        className={cn("size-2 rounded-full", connected ? "bg-success" : "bg-warning animate-pulse")}
        aria-hidden
      />
      {connected ? "live" : "reconnecting (polling)"}
    </span>
  );
}
