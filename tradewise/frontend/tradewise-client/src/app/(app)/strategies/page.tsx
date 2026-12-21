"use client";

import Link from "next/link";
import { BarChart3, Eye, Trash2 } from "lucide-react";
import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { EmptyState } from "@/components/common/empty-state";
import { useDeleteStrategy, useStrategies } from "@/hooks/use-strategies";
import { useMonitors } from "@/hooks/use-notifications";
import { formatDateTime } from "@/lib/utils/format";
import { toErrorMessage } from "@/lib/utils/errors";
import type { StrategyResponse } from "@/types/strategy";

function plural(count: number, word: string) {
  return `${count} ${word}${count === 1 ? "" : "s"}`;
}

export default function StrategiesPage() {
  const strategies = useStrategies();
  const monitors = useMonitors();
  const deleteStrategy = useDeleteStrategy();

  function handleDelete(strategy: StrategyResponse) {
    const running = monitors.data?.filter((monitor) => monitor.strategyId === strategy.id).length ?? 0;
    const extra = running > 0 ? ` Its ${plural(running, "live monitor")} will be stopped too.` : "";
    if (!window.confirm(`Delete strategy "${strategy.name}"?${extra}`)) return;
    deleteStrategy.mutate(strategy.id);
  }

  return (
    <PageContainer className="space-y-6">
      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <h1 className="page-title">Strategies</h1>
          <p className="page-subtitle">Create and save buy/sell rule sets for backtesting and live alerts.</p>
        </div>
        <Link href="/strategies/new" className="primary-btn">Create strategy</Link>
      </div>

      {deleteStrategy.isError ? <ErrorState message={toErrorMessage(deleteStrategy.error)} /> : null}
      {strategies.isLoading ? <LoadingState label="Loading strategies..." /> : null}
      {strategies.isError ? <ErrorState message={toErrorMessage(strategies.error)} /> : null}
      {strategies.data && strategies.data.length === 0 ? (
        <EmptyState title="No strategies yet" description="Build your first rule-based strategy." />
      ) : null}
      {strategies.data && strategies.data.length > 0 ? (
        <div className="grid gap-4 xl:grid-cols-2">
          {strategies.data.map((strategy) => {
            const running = monitors.data?.filter((monitor) => monitor.strategyId === strategy.id && monitor.active).length ?? 0;
            return (
              <div key={strategy.id} className="panel flex flex-col p-5">
                <div className="mb-3 flex items-start justify-between gap-4">
                  <div className="min-w-0">
                    <Link href={`/strategies/${strategy.id}`} className="truncate text-lg font-semibold text-slate-100 hover:text-brand">
                      {strategy.name}
                    </Link>
                    <p className="mt-1 text-sm text-muted">{strategy.description || "No description provided."}</p>
                  </div>
                  <span className="shrink-0 rounded-full border border-border px-3 py-1 text-xs text-muted">{formatDateTime(strategy.createdAt)}</span>
                </div>
                <div className="mb-4 flex flex-wrap gap-2 text-xs">
                  <span className="rounded-full bg-emerald-500/10 px-2.5 py-1 text-emerald-300">{plural(strategy.buyRules, "BUY rule")}</span>
                  <span className="rounded-full bg-red-500/10 px-2.5 py-1 text-red-300">{plural(strategy.sellRules, "SELL rule")}</span>
                  <span className="rounded-full bg-slate-800 px-2.5 py-1 text-slate-300">{plural(strategy.totalConditions, "condition")}</span>
                  {running > 0 ? <span className="rounded-full bg-brand/15 px-2.5 py-1 text-brand">{plural(running, "live monitor")}</span> : null}
                </div>
                <div className="mt-auto flex flex-wrap gap-2">
                  <Link href={`/strategies/${strategy.id}`} className="secondary-btn">
                    <Eye className="mr-2 h-4 w-4" /> View
                  </Link>
                  <Link href={`/backtest?strategyId=${strategy.id}`} className="secondary-btn">
                    <BarChart3 className="mr-2 h-4 w-4" /> Backtest
                  </Link>
                  <button
                    type="button"
                    className="secondary-btn px-3"
                    aria-label={`Delete ${strategy.name}`}
                    title="Delete strategy"
                    disabled={deleteStrategy.isPending}
                    onClick={() => handleDelete(strategy)}
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      ) : null}
    </PageContainer>
  );
}
