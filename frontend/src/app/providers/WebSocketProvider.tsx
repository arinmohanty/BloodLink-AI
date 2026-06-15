import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { Client } from "@stomp/stompjs";
import { useQueryClient } from "@tanstack/react-query";
import { createStompClient, topics } from "@/lib/ws";
import { getAccessToken } from "@/lib/apiClient";
import { useAuth } from "./AuthProvider";
import { qk } from "@/lib/queryKeys";

interface WsContextValue {
  connected: boolean;
  /** Subscribe to a topic; returns an unsubscribe fn. Safe before connect (queues). */
  subscribe: (destination: string, handler: (body: unknown) => void) => () => void;
}

const WsContext = createContext<WsContextValue | null>(null);

/**
 * Owns the single STOMP connection. WebSocket messages are pushed into the React
 * Query cache (invalidate/setQueryData) so REST and realtime share one source of
 * truth (component-hierarchy.md §4). `connected` lets live views fall back to
 * polling when the socket is down.
 */
export function WebSocketProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const clientRef = useRef<Client | null>(null);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!user) return;
    // Token lives in apiClient's memory; read the freshest value at each (re)connect.
    const client = createStompClient(getAccessToken);
    client.beforeConnect = () => {
      client.connectHeaders = { Authorization: `Bearer ${getAccessToken() ?? ""}` };
    };

    client.onConnect = () => {
      setConnected(true);
      // Personal notification queue → bump unread count + toast handled by NotificationBell.
      client.subscribe(topics.userNotifications, () => {
        queryClient.invalidateQueries({ queryKey: qk.notifications.unreadCount });
        queryClient.invalidateQueries({ queryKey: ["notifications"] });
      });
    };
    client.onWebSocketClose = () => setConnected(false);
    client.onStompError = () => setConnected(false);

    client.activate();
    clientRef.current = client;
    return () => {
      client.deactivate();
      clientRef.current = null;
      setConnected(false);
    };
  }, [user, queryClient]);

  const subscribe: WsContextValue["subscribe"] = (destination, handler) => {
    const client = clientRef.current;
    if (!client || !client.connected) return () => {};
    const sub = client.subscribe(destination, (msg) => {
      try {
        handler(JSON.parse(msg.body));
      } catch {
        handler(msg.body);
      }
    });
    return () => sub.unsubscribe();
  };

  return <WsContext.Provider value={{ connected, subscribe }}>{children}</WsContext.Provider>;
}

export function useWebSocket() {
  const ctx = useContext(WsContext);
  if (!ctx) throw new Error("useWebSocket must be used within WebSocketProvider");
  return ctx;
}
