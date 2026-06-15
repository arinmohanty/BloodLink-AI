import { Badge } from "@/components/ui/badge";
import { cn } from "@/lib/utils";

type Variant = "success" | "warning" | "danger" | "info" | "muted" | "default";

// Canonical status → color map (design-system.md §2.2). One mapping, used in every
// portal, so a badge always means the same thing.
const MAP: Record<string, Variant> = {
  // unit status
  AVAILABLE: "success", TESTING: "info", RESERVED: "info", COLLECTED: "muted",
  DISTRIBUTED: "muted", EXPIRED: "danger", DISCARDED: "danger",
  // request status
  FULFILLED: "success", PENDING: "info", APPROVED: "info",
  PARTIALLY_FULFILLED: "warning", REJECTED: "danger", CANCELLED: "muted",
  // priority
  ROUTINE: "info", URGENT: "warning", CRITICAL: "danger",
  // shortage risk + insight severity
  LOW: "success", MEDIUM: "warning", HIGH: "warning", WARNING: "warning", INFO: "info",
  // eligibility
  ELIGIBLE: "success", TEMPORARILY_DEFERRED: "warning",
  PERMANENTLY_DEFERRED: "danger", CONSULT_STAFF: "info",
};

export function StatusBadge({ status, className }: { status: string; className?: string }) {
  const variant = MAP[status] ?? "default";
  const isCritical = status === "CRITICAL";
  return (
    <Badge
      variant={variant}
      className={cn(isCritical && "animate-pulse-critical", className)}
      aria-label={`status: ${status.toLowerCase().replace(/_/g, " ")}`}
    >
      {status.replace(/_/g, " ")}
    </Badge>
  );
}
