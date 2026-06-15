import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/apiClient";
import { qk } from "@/lib/queryKeys";
import type { NotificationView, PageResponse } from "@/types/api";

export function useNotifications(unreadOnly: boolean, page: number) {
  return useQuery({
    queryKey: qk.notifications.list(unreadOnly, page),
    queryFn: () => api.get<PageResponse<NotificationView>>(`/notifications?unreadOnly=${unreadOnly}&page=${page}`),
  });
}

export function useMarkRead() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api.post(`/notifications/${id}/read`),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["notifications"] });
      qc.invalidateQueries({ queryKey: qk.notifications.unreadCount });
    },
  });
}

export function useMarkAllRead() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: () => api.post("/notifications/read-all"),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ["notifications"] });
      qc.invalidateQueries({ queryKey: qk.notifications.unreadCount });
    },
  });
}
