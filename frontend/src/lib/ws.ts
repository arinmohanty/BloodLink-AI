import { Client, type IMessage } from "@stomp/stompjs";

// STOMP topic builders mirroring api-design.md §3.10.
export const topics = {
  tenantRequests: (tenantId: string) => `/topic/tenant.${tenantId}.requests`,
  tenantInventory: (tenantId: string) => `/topic/tenant.${tenantId}.inventory`,
  emergencyBoard: "/topic/emergency.board",
  userNotifications: "/user/queue/notifications",
  userAlerts: "/user/queue/alerts",
};

/**
 * Creates a STOMP client that authenticates with the access token at CONNECT.
 * The WebSocketProvider owns the lifecycle; this just wires the @stomp/stompjs
 * client to our /ws endpoint (proxied to the backend in dev, Nginx in prod).
 */
export function createStompClient(getToken: () => string | null): Client {
  return new Client({
    brokerURL: `${location.protocol === "https:" ? "wss" : "ws"}://${location.host}/ws`,
    connectHeaders: { Authorization: `Bearer ${getToken() ?? ""}` },
    reconnectDelay: 4000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
  });
}

export type StompHandler = (body: unknown, message: IMessage) => void;
