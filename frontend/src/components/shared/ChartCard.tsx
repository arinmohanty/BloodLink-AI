import type { ReactNode } from "react";

/**
 * Chart container with title, last-updated stamp, and a visually-hidden
 * <figcaption> summary so dashboards are meaningful to screen readers
 * (design-system §6, a11y §9).
 */
export function ChartCard({
  title,
  updatedAt,
  summary,
  action,
  children,
}: {
  title: string;
  updatedAt?: string;
  summary: string;
  action?: ReactNode;
  children: ReactNode;
}) {
  return (
    <figure className="rounded-lg border bg-card text-card-foreground shadow-sm">
      <div className="flex items-center justify-between p-6 pb-2">
        <div>
          <h3 className="font-semibold">{title}</h3>
          {updatedAt && <p className="text-xs text-muted-foreground">Updated {updatedAt}</p>}
        </div>
        {action}
      </div>
      <div className="p-6 pt-0">
        <figcaption className="sr-only">{summary}</figcaption>
        {children}
      </div>
    </figure>
  );
}
