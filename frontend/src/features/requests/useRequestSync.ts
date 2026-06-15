import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useWebSocket } from "@/app/providers/WebSocketProvider";
import { useAuth } from "@/app/providers/AuthProvider";
import { topics } from "@/lib/ws";

/**
 * Subscribes to the caller's tenant request topic and invalidates the requests
 * cache on any live transition, so hospital/bank request views update without a
 * refresh. Returns the socket's connected state for <LiveIndicator>.
 */
export function useWebSocketRequestSync(): boolean {
  const { connected, subscribe } = useWebSocket();
  const { user } = useAuth();
  const qc = useQueryClient();

  useEffect(() => {
    if (!connected || !user?.tenantId) return;
    const unsub = subscribe(topics.tenantRequests(user.tenantId), () => {
      qc.invalidateQueries({ queryKey: ["requests"] });
    });
    return unsub;
  }, [connected, user?.tenantId, subscribe, qc]);

  return connected;
}
