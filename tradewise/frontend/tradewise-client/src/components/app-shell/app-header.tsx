"use client";

import { Bell, LogOut, Menu } from "lucide-react";
import { useAuthStore } from "@/store/auth-store";
import { useUiStore } from "@/store/ui-store";
import { useLivePricesStore } from "@/store/live-prices-store";
import { useNotificationSummary } from "@/hooks/use-notifications";
import { useLogout } from "@/hooks/use-auth";
import { cn } from "@/lib/utils/cn";

const STATUS_LABEL = {
  idle: "Offline",
  connecting: "Connecting…",
  connected: "Live",
  disconnected: "Reconnecting…",
} as const;

export function AppHeader() {
  const user = useAuthStore((state) => state.user);
  const setNotificationsOpen = useUiStore((state) => state.setNotificationsOpen);
  const setMobileNavOpen = useUiStore((state) => state.setMobileNavOpen);
  const status = useLivePricesStore((state) => state.status);
  const summary = useNotificationSummary();
  const logout = useLogout();
  const unread = summary.data?.unreadNotifications ?? 0;

  return (
    <header className="sticky top-0 z-40 flex items-center justify-between gap-3 border-b border-border bg-panel/95 px-4 py-4 backdrop-blur md:px-6">
      <div className="flex items-center gap-3">
        <button type="button" className="secondary-btn px-3 lg:hidden" aria-label="Open menu" onClick={() => setMobileNavOpen(true)}>
          <Menu className="h-4 w-4" />
        </button>
        <div>
          <p className="text-lg font-semibold text-slate-100">Welcome back</p>
          <p className="hidden text-sm text-muted sm:block">Track portfolios, strategies, and backtests in one place.</p>
        </div>
      </div>
      <div className="flex items-center gap-3">
        <span className="hidden items-center gap-2 text-xs text-muted sm:inline-flex" title="Realtime connection">
          <span
            className={cn(
              "h-2 w-2 rounded-full",
              status === "connected" ? "bg-emerald-400" : status === "idle" ? "bg-slate-500" : "bg-amber-400",
            )}
          />
          {STATUS_LABEL[status]}
        </span>
        <button
          className="secondary-btn relative px-3"
          onClick={() => setNotificationsOpen(true)}
          type="button"
          aria-label={unread > 0 ? `Notifications (${unread} unread)` : "Notifications"}
        >
          <Bell className="h-4 w-4" />
          {unread > 0 ? (
            <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-danger px-1 text-[10px] font-semibold text-white">
              {unread > 99 ? "99+" : unread}
            </span>
          ) : null}
        </button>
        <div className="hidden rounded-xl border border-border bg-slate-900/70 px-3 py-2 text-sm text-slate-200 md:block">
          {user?.email ?? "User"}
        </div>
        <button className="secondary-btn px-3" type="button" aria-label="Log out" title="Log out" onClick={logout}>
          <LogOut className="h-4 w-4" />
        </button>
      </div>
    </header>
  );
}
