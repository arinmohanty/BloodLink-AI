import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useNotifications, useMarkRead, useMarkAllRead } from "@/features/notifications/api";
import type { NotificationView } from "@/types/api";
import { PageHeader } from "@/components/shared/PageHeader";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { EmptyState, TableSkeleton } from "@/components/shared/states";
import { relativeTime } from "@/lib/format";
import { cn } from "@/lib/utils";

export function NotificationsPage() {
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [page] = useState(0);
  const { data, isLoading } = useNotifications(unreadOnly, page);
  const markRead = useMarkRead();
  const markAll = useMarkAllRead();
  const navigate = useNavigate();

  const open = (n: NotificationView) => {
    if (!n.read) markRead.mutate(n.id);
    if (n.linkPath) navigate(n.linkPath);
  };

  return (
    <div>
      <PageHeader
        title="Notifications"
        action={<Button variant="outline" size="sm" onClick={() => markAll.mutate()} disabled={markAll.isPending}>Mark all read</Button>}
      />
      <div className="mb-4 flex gap-2">
        {[["All", false], ["Unread", true]].map(([label, val]) => (
          <button key={label as string} onClick={() => setUnreadOnly(val as boolean)}
            className={cn("rounded-full px-3 py-1 text-sm", unreadOnly === val ? "bg-primary text-primary-foreground" : "bg-muted")}>
            {label as string}
          </button>
        ))}
      </div>

      {isLoading ? <TableSkeleton /> : data && data.content.length > 0 ? (
        <div className="space-y-2">
          {data.content.map((n) => (
            <Card key={n.id} className={cn("cursor-pointer transition-colors hover:bg-muted/50", !n.read && "border-l-4 border-l-primary")}
              onClick={() => open(n)}>
              <CardContent className="flex items-start justify-between gap-3 p-4">
                <div>
                  <p className={cn("text-sm", !n.read && "font-semibold")}>{n.title}</p>
                  <p className="text-sm text-muted-foreground">{n.body}</p>
                </div>
                <span className="shrink-0 text-xs text-muted-foreground">{relativeTime(n.createdAt)}</span>
              </CardContent>
            </Card>
          ))}
        </div>
      ) : (
        <EmptyState title="No notifications" description="Alerts, request updates and reminders will show up here." />
      )}
    </div>
  );
}
