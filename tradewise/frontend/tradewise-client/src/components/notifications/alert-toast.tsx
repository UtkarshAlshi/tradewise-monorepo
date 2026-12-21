"use client";

import { useEffect } from "react";
import { X } from "lucide-react";
import { useUiStore } from "@/store/ui-store";
import { NotificationBody } from "@/components/notifications/notification-body";

export function AlertToast() {
  const toast = useUiStore((state) => state.toast);
  const dismiss = useUiStore((state) => state.dismissToast);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(dismiss, 8000);
    return () => window.clearTimeout(timer);
  }, [toast, dismiss]);

  if (!toast) return null;

  return (
    <div role="status" aria-live="polite" className="fixed bottom-4 right-4 z-[60] w-[calc(100%-2rem)] max-w-sm">
      <div className="panel flex items-start gap-3 border-brand/40 p-4">
        <div className="flex-1">
          <p className="mb-1 text-xs font-medium uppercase tracking-wide text-brand">New alert</p>
          <NotificationBody item={toast} />
        </div>
        <button type="button" className="text-muted hover:text-slate-100" aria-label="Dismiss" onClick={dismiss}>
          <X className="h-4 w-4" />
        </button>
      </div>
    </div>
  );
}
