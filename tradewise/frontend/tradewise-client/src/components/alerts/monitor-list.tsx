"use client";

import { Pause, Play, Trash2 } from "lucide-react";
import Link from "next/link";
import { useMonitorActions } from "@/hooks/use-notifications";
import { formatCurrency, formatDateTime } from "@/lib/utils/format";
import { SignalBadge } from "@/components/notifications/notification-body";
import type { StrategyMonitor } from "@/types/notification";
import type { PriceMap } from "@/types/market";

type Props = {
  monitors: StrategyMonitor[];
  prices: PriceMap;
  showStrategy?: boolean;
};

function WarmUp({ monitor }: { monitor: StrategyMonitor }) {
  if (!monitor.active) return <span className="text-muted">Paused</span>;
  if (monitor.barsRequired <= 0 || monitor.barsCollected >= monitor.barsRequired) {
    return <span className="text-emerald-300">Watching</span>;
  }
  const percent = Math.min(100, Math.round((monitor.barsCollected / monitor.barsRequired) * 100));
  return (
    <div className="w-32">
      <div className="mb-1 flex justify-between text-xs text-muted">
        <span>Warming up</span>
        <span>{monitor.barsCollected}/{monitor.barsRequired}</span>
      </div>
      <div className="h-1.5 rounded-full bg-slate-800">
        <div className="h-1.5 rounded-full bg-amber-400" style={{ width: `${percent}%` }} />
      </div>
    </div>
  );
}

export function MonitorList({ monitors, prices, showStrategy = true }: Props) {
  const { toggle, remove } = useMonitorActions();

  return (
    <div className="panel overflow-x-auto">
      <table className="min-w-full divide-y divide-border text-sm">
        <thead className="bg-slate-950/30 text-left text-muted">
          <tr>
            {showStrategy ? <th className="px-4 py-3 font-medium">Strategy</th> : null}
            <th className="px-4 py-3 font-medium">Symbol</th>
            <th className="px-4 py-3 text-right font-medium">Price</th>
            <th className="px-4 py-3 font-medium">Status</th>
            <th className="px-4 py-3 font-medium">Last signal</th>
            <th className="px-4 py-3"><span className="sr-only">Actions</span></th>
          </tr>
        </thead>
        <tbody className="divide-y divide-border">
          {monitors.map((monitor) => (
            <tr key={monitor.id} className="text-slate-200">
              {showStrategy ? (
                <td className="px-4 py-3">
                  <Link href={`/strategies/${monitor.strategyId}`} className="hover:text-brand">{monitor.strategyName}</Link>
                </td>
              ) : null}
              <td className="px-4 py-3 font-medium">{monitor.symbol}</td>
              <td className="px-4 py-3 text-right tabular-nums">
                {prices[monitor.symbol] !== undefined ? formatCurrency(prices[monitor.symbol]) : <span className="text-muted">—</span>}
              </td>
              <td className="px-4 py-3"><WarmUp monitor={monitor} /></td>
              <td className="px-4 py-3">
                {monitor.lastSignal ? (
                  <span className="inline-flex items-center gap-2">
                    <SignalBadge signal={monitor.lastSignal} />
                    <span className="text-xs text-muted">{formatDateTime(monitor.lastTriggeredAt)}</span>
                  </span>
                ) : (
                  <span className="text-muted">None yet</span>
                )}
              </td>
              <td className="px-4 py-3">
                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    className="secondary-btn px-3"
                    aria-label={monitor.active ? "Pause monitor" : "Resume monitor"}
                    title={monitor.active ? "Pause" : "Resume"}
                    disabled={toggle.isPending}
                    onClick={() => toggle.mutate({ id: monitor.id, active: !monitor.active })}
                  >
                    {monitor.active ? <Pause className="h-4 w-4" /> : <Play className="h-4 w-4" />}
                  </button>
                  <button
                    type="button"
                    className="secondary-btn px-3"
                    aria-label="Delete monitor"
                    title="Delete"
                    disabled={remove.isPending}
                    onClick={() => {
                      if (window.confirm(`Stop monitoring ${monitor.symbol} with "${monitor.strategyName}"?`)) remove.mutate(monitor.id);
                    }}
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
