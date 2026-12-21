import type { PortfolioGrowthPoint } from "@/types/dashboard";
import { formatCurrency } from "@/lib/utils/format";

function monthLabel(value: string) {
  const [year, month] = value.split("-").map(Number);
  if (!year || !month) return value;
  return new Intl.DateTimeFormat("en-US", { month: "short", year: "2-digit" }).format(new Date(year, month - 1, 1));
}

export function PortfolioGrowthChart({ data }: { data: PortfolioGrowthPoint[] }) {
  const max = Math.max(...data.map((point) => Number(point.value)), 1);

  return (
    <div className="panel p-5">
      <div className="mb-4">
        <p className="text-lg font-semibold text-slate-100">Capital invested</p>
        <p className="text-sm text-muted">Cumulative cost of your holdings, by purchase month.</p>
      </div>
      {data.length === 0 ? (
        <div className="flex h-64 items-center justify-center rounded-xl border border-dashed border-border text-sm text-muted">
          Add assets to a portfolio to see how your invested capital grows.
        </div>
      ) : (
        <div className="flex h-64 items-end gap-2 overflow-x-auto rounded-xl border border-border bg-slate-950/30 p-4 sm:gap-4">
          {data.map((point) => (
            <div key={point.date} className="flex min-w-12 flex-1 flex-col items-center gap-3">
              <div className="flex h-40 w-full items-end rounded-lg bg-slate-900/70 p-1.5" title={`${monthLabel(point.date)}: ${formatCurrency(point.value)}`}>
                <div className="w-full rounded-md bg-brand" style={{ height: `${Math.max((Number(point.value) / max) * 100, 4)}%` }} />
              </div>
              <div className="text-center">
                <p className="text-xs text-muted">{monthLabel(point.date)}</p>
                <p className="text-xs text-slate-200">{formatCurrency(point.value)}</p>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
