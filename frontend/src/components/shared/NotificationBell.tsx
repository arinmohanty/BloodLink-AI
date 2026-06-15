import { Link } from "react-router-dom";
import { Bell } from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import { useWebSocket } from "@/app/providers/WebSocketProvider";
import { Button } from "@/components/ui/button";

// Unread badge. WebSocket pushes invalidate the count (WebSocketProvider); when
// the socket is down we poll every 30s so the badge still moves.
export function NotificationBell() {
  const { connected } = useWebSocket();
  const { data } = useQuery({
    queryKey: qk.notifications.unreadCount,
    queryFn: () => api.get<{ unread: number }>("/notifications/unread-count"),
    refetchInterval: connected ? false : 30_000,
  });
  const unread = data?.unread ?? 0;

  return (
    <Button asChild variant="ghost" size="icon" className="relative" aria-label={`Notifications, ${unread} unread`}>
      <Link to="/notifications">
        <Bell className="size-5" />
        {unread > 0 && (
          <span className="absolute -right-0.5 -top-0.5 flex size-4 items-center justify-center rounded-full bg-primary text-[10px] font-bold text-primary-foreground tabular-nums">
            {unread > 9 ? "9+" : unread}
          </span>
        )}
      </Link>
    </Button>
  );
}
