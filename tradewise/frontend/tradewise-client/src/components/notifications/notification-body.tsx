import type { NotificationItem } from "@/types/notification";
import { formatCurrency } from "@/lib/utils/format";

export function SignalBadge({ signal }: { signal?: string | null }) {
  if (!signal) return null;
  const buy = signal === "BUY";
  return (
    <span
      className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${buy ? "bg-emerald-500/15 text-emerald-300" : "bg-red-500/15 text-red-300"}`}
    >
      {signal}
    </span>
  );
}

export function NotificationBody({ item }: { item: NotificationItem }) {
  return (
    <div>
      {item.symbol || item.signal ? (
        <div className="mb-1 flex items-center gap-2 text-sm">
          <SignalBadge signal={item.signal} />
          {item.symbol ? <span className="font-semibold text-slate-100">{item.symbol}</span> : null}
          {item.price !== null && item.price !== undefined ? <span className="text-muted">@ {formatCurrency(item.price)}</span> : null}
        </div>
      ) : null}
      <p className="text-sm text-slate-200">{item.message}</p>
    </div>
  );
}
