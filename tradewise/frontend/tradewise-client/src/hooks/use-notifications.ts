"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  createMonitor,
  deleteMonitor,
  deleteNotification,
  getMonitors,
  getNotifications,
  getNotificationSummary,
  markAllNotificationsRead,
  markNotificationRead,
  setMonitorActive,
} from "@/lib/api/notifications";
import { useAuthStore } from "@/store/auth-store";
import type { CreateMonitorRequest } from "@/types/notification";

function useToken() {
  return useAuthStore((state) => state.token);
}

function useInvalidateNotifications() {
  const queryClient = useQueryClient();
  return () => {
    queryClient.invalidateQueries({ queryKey: ["notifications"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
  };
}

export function useNotificationsList(enabled = true) {
  const token = useToken();
  return useQuery({
    queryKey: ["notifications", "list"],
    queryFn: () => getNotifications(token!),
    enabled: Boolean(token) && enabled,
  });
}

export function useNotificationSummary() {
  const token = useToken();
  return useQuery({
    queryKey: ["notifications", "summary"],
    queryFn: () => getNotificationSummary(token!),
    enabled: Boolean(token),
    // Safety net in case the WebSocket is down.
    refetchInterval: 60_000,
  });
}

export function useNotificationActions() {
  const token = useToken();
  const invalidate = useInvalidateNotifications();

  const markRead = useMutation({ mutationFn: (id: number) => markNotificationRead(id, token!), onSuccess: invalidate });
  const markAllRead = useMutation({ mutationFn: () => markAllNotificationsRead(token!), onSuccess: invalidate });
  const remove = useMutation({ mutationFn: (id: number) => deleteNotification(id, token!), onSuccess: invalidate });

  return { markRead, markAllRead, remove };
}

export function useMonitors() {
  const token = useToken();
  return useQuery({
    queryKey: ["monitors"],
    queryFn: () => getMonitors(token!),
    enabled: Boolean(token),
    // Warm-up progress (barsCollected) advances as prices stream in.
    refetchInterval: 30_000,
  });
}

export function useMonitorActions() {
  const token = useToken();
  const queryClient = useQueryClient();
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ["monitors"] });
    queryClient.invalidateQueries({ queryKey: ["notifications", "summary"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
  };

  const create = useMutation({ mutationFn: (payload: CreateMonitorRequest) => createMonitor(payload, token!), onSuccess: invalidate });
  const toggle = useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) => setMonitorActive(id, active, token!),
    onSuccess: invalidate,
  });
  const remove = useMutation({ mutationFn: (id: number) => deleteMonitor(id, token!), onSuccess: invalidate });

  return { create, toggle, remove };
}
