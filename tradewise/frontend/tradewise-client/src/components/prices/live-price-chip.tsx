import { formatCurrency } from "@/lib/utils/format";
import { cn } from "@/lib/utils/cn";

export function LivePriceChip({ symbol, price, live }: { symbol: string; price?: number; live?: boolean }) {
  return (
    <div className="inline-flex items-center rounded-full border border-border bg-slate-900/60 px-3 py-2 text-xs text-slate-200">
      <span className={cn("mr-2 h-1.5 w-1.5 rounded-full", live ? "bg-emerald-400" : "bg-slate-600")} title={live ? "Streaming" : "Last quote"} />
      <span className="mr-2 font-semibold">{symbol}</span>
      <span className={price !== undefined ? "tabular-nums text-slate-100" : "text-muted"}>
        {price !== undefined ? formatCurrency(price) : "No quote"}
      </span>
    </div>
  );
}
