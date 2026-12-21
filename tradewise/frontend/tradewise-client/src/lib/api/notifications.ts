import { apiFetch } from "@/lib/api/client";
import type {
  CreateMonitorRequest,
  NotificationItem,
  NotificationSummary,
  StrategyMonitor,
} from "@/types/notification";

const BASE = "/api/notifications";

export function getNotifications(token: string, limit = 50) {
  return apiFetch<NotificationItem[]>(`${BASE}?limit=${limit}`, {}, token);
}

export function getNotificationSummary(token: string) {
  return apiFetch<NotificationSummary>(`${BASE}/summary`, {}, token);
}

export function markNotificationRead(id: number, token: string) {
  return apiFetch<NotificationItem>(`${BASE}/${id}/read`, { method: "PATCH" }, token);
}

export function markAllNotificationsRead(token: string) {
  return apiFetch<{ updated: number }>(`${BASE}/read-all`, { method: "POST" }, token);
}

export function deleteNotification(id: number, token: string) {
  return apiFetch<void>(`${BASE}/${id}`, { method: "DELETE" }, token);
}

export function getMonitors(token: string) {
  return apiFetch<StrategyMonitor[]>(`${BASE}/monitors`, {}, token);
}

export function createMonitor(payload: CreateMonitorRequest, token: string) {
  return apiFetch<StrategyMonitor>(`${BASE}/monitors`, { method: "POST", body: JSON.stringify(payload) }, token);
}

export function setMonitorActive(id: number, active: boolean, token: string) {
  return apiFetch<StrategyMonitor>(`${BASE}/monitors/${id}`, { method: "PATCH", body: JSON.stringify({ active }) }, token);
}

export function deleteMonitor(id: number, token: string) {
  return apiFetch<void>(`${BASE}/monitors/${id}`, { method: "DELETE" }, token);
}
