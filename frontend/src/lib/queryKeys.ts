// Single source of React Query keys (component-hierarchy.md §4). Typo-proof
// invalidation: WebSocket handlers and mutations invalidate via these factories,
// never ad-hoc string arrays.
export const qk = {
  me: ["me"] as const,
  donor: {
    me: ["donor", "me"] as const,
    eligibility: ["donor", "eligibility"] as const,
    alerts: (page: number) => ["donor", "alerts", page] as const,
  },
  inventory: {
    summary: ["inventory", "summary"] as const,
    units: (filters: Record<string, unknown>) => ["inventory", "units", filters] as const,
    availability: (filters: Record<string, unknown>) => ["inventory", "availability", filters] as const,
  },
  requests: {
    list: (filters: Record<string, unknown>) => ["requests", "list", filters] as const,
    detail: (id: string) => ["requests", "detail", id] as const,
    timeline: (id: string) => ["requests", "timeline", id] as const,
  },
  emergency: {
    alerts: (requestId: string) => ["emergency", "alerts", requestId] as const,
  },
  notifications: {
    list: (unreadOnly: boolean, page: number) => ["notifications", unreadOnly, page] as const,
    unreadCount: ["notifications", "unreadCount"] as const,
  },
  public: {
    stats: ["public", "stats"] as const,
    camps: (city?: string) => ["public", "camps", city ?? "all"] as const,
  },
} as const;
