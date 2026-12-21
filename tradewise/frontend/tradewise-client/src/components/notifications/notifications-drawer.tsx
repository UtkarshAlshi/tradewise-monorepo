"use client";

import { useEffect } from "react";
import Link from "next/link";
import { Check, Trash2, X } from "lucide-react";
import { useUiStore } from "@/store/ui-store";
import { useNotificationActions, useNotificationsList } from "@/hooks/use-notifications";
import { formatDateTime } from "@/lib/utils/format";
import { toErrorMessage } from "@/lib/utils/errors";
import { NotificationBody } from "@/components/notifications/notification-body";

export function NotificationsDrawer() {
  const open = useUiStore((state) => state.notificationsOpen);
  const setOpen = useUiStore((state) => state.setNotificationsOpen);
  const list = useNotificationsList(open);
  const { markRead, markAllRead, remove } = useNotificationActions();

  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => event.key === "Escape" && setOpen(false);
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, setOpen]);

  if (!open) return null;

  const items = list.data ?? [];
  const hasUnread = items.some((item) => !item.read);

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-black/40" onClick={() => setOpen(false)}>
      <div
        role="dialog"
        aria-label="Notifications"
        className="flex h-full w-full max-w-md flex-col border-l border-border bg-panel p-5 shadow-panel"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="mb-4 flex items-center justify-between">
          <div>
            <p className="text-lg font-semibold text-slate-100">Notifications</p>
            <p className="text-sm text-muted">Signals from your live strategy monitors.</p>
          </div>
          <button className="secondary-btn px-3" type="button" aria-label="Close" onClick={() => setOpen(false)}>
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="mb-4 flex items-center gap-2">
          <button type="button" className="secondary-btn" disabled={!hasUnread || markAllRead.isPending} onClick={() => markAllRead.mutate()}>
            Mark all read
          </button>
          <Link href="/alerts" className="secondary-btn" onClick={() => setOpen(false)}>
            Manage alerts
          </Link>
        </div>
        <div className="space-y-3 overflow-y-auto">
          {list.isLoading ? <div className="panel-alt p-4 text-sm text-muted">Loading…</div> : null}
          {list.isError ? <div className="panel-alt p-4 text-sm text-red-300">{toErrorMessage(list.error)}</div> : null}
          {list.isSuccess && items.length === 0 ? (
            <div className="panel-alt p-4 text-sm text-muted">
              No notifications yet. Start a live monitor on the Alerts page to get BUY/SELL signals here.
            </div>
          ) : null}
          {items.map((item) => (
            <div key={item.id} className="panel-alt p-4">
              <div className="mb-2 flex items-center justify-between gap-3">
                <span className="inline-flex items-center gap-2 text-xs text-muted">
                  <span className={`inline-flex h-2.5 w-2.5 rounded-full ${item.read ? "bg-slate-600" : "bg-brand"}`} />
                  {formatDateTime(item.createdAt)}
                </span>
                <span className="flex gap-1">
                  {!item.read ? (
                    <button type="button" className="secondary-btn px-2 py-1" aria-label="Mark as read" title="Mark as read" onClick={() => markRead.mutate(item.id)}>
                      <Check className="h-3.5 w-3.5" />
                    </button>
                  ) : null}
                  <button type="button" className="secondary-btn px-2 py-1" aria-label="Delete" title="Delete" onClick={() => remove.mutate(item.id)}>
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </span>
              </div>
              <NotificationBody item={item} />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
