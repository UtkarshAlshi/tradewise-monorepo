"use client";

import { useMemo } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { ArrowLeft, BarChart3, Trash2 } from "lucide-react";
import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { CreateMonitorForm } from "@/components/alerts/create-monitor-form";
import { MonitorList } from "@/components/alerts/monitor-list";
import { useDeleteStrategy, useStrategies, useStrategy } from "@/hooks/use-strategies";
import { useMonitors } from "@/hooks/use-notifications";
import { useLivePrices } from "@/hooks/use-live-prices";
import { describeCondition } from "@/lib/utils/strategy";
import { formatDateTime } from "@/lib/utils/format";
import { toErrorMessage } from "@/lib/utils/errors";
import { ApiError } from "@/lib/api/client";

export default function StrategyDetailPage() {
  const router = useRouter();
  const { strategyId } = useParams<{ strategyId: string }>();
  const strategy = useStrategy(strategyId);
  const strategies = useStrategies();
  const monitors = useMonitors();
  const deleteStrategy = useDeleteStrategy();

  const ownMonitors = useMemo(
    () => monitors.data?.filter((monitor) => monitor.strategyId === strategyId) ?? [],
    [monitors.data, strategyId],
  );
  const { prices } = useLivePrices(ownMonitors.map((monitor) => monitor.symbol));

  if (strategy.isLoading) return <PageContainer><LoadingState label="Loading strategy..." /></PageContainer>;
  if (strategy.isError || !strategy.data) {
    const notFound = strategy.error instanceof ApiError && (strategy.error.status === 404 || strategy.error.status === 403);
    return (
      <PageContainer className="space-y-4">
        <ErrorState message={notFound ? "Strategy not found." : toErrorMessage(strategy.error)} />
        <Link href="/strategies" className="secondary-btn">Back to strategies</Link>
      </PageContainer>
    );
  }

  const data = strategy.data;

  return (
    <PageContainer className="space-y-6">
      <Link href="/strategies" className="inline-flex items-center gap-2 text-sm text-muted hover:text-slate-100">
        <ArrowLeft className="h-4 w-4" /> All strategies
      </Link>

      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div className="min-w-0">
          <h1 className="page-title truncate">{data.name}</h1>
          <p className="page-subtitle">{data.description || "No description provided."} · Created {formatDateTime(data.createdAt)}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link href={`/backtest?strategyId=${data.id}`} className="primary-btn">
            <BarChart3 className="mr-2 h-4 w-4" /> Backtest
          </Link>
          <button
            type="button"
            className="secondary-btn"
            disabled={deleteStrategy.isPending}
            onClick={() => {
              const extra = ownMonitors.length > 0 ? " Its live monitors will be stopped too." : "";
              if (!window.confirm(`Delete strategy "${data.name}"?${extra}`)) return;
              deleteStrategy.mutate(data.id, { onSuccess: () => router.replace("/strategies") });
            }}
          >
            <Trash2 className="mr-2 h-4 w-4" /> Delete
          </button>
        </div>
      </div>

      {deleteStrategy.isError ? <ErrorState message={toErrorMessage(deleteStrategy.error)} /> : null}

      <div className="grid gap-4 lg:grid-cols-2">
        {(["BUY", "SELL"] as const).map((action) => {
          const rules = data.rules.filter((rule) => rule.action === action);
          return (
            <div key={action} className="panel p-5">
              <p className={`mb-3 text-lg font-semibold ${action === "BUY" ? "text-emerald-300" : "text-red-300"}`}>
                {action === "BUY" ? "Enter (BUY) when" : "Exit (SELL) when"}
              </p>
              {rules.length === 0 ? (
                <p className="text-sm text-muted">
                  {action === "SELL" ? "No SELL rule: backtests hold the position until the last day." : "No BUY rule."}
                </p>
              ) : (
                <div className="space-y-3">
                  {rules.map((rule, index) => (
                    <div key={rule.id ?? index}>
                      {index > 0 ? <p className="mb-3 text-center text-xs uppercase tracking-wide text-muted">or</p> : null}
                      <div className="panel-alt space-y-1 p-4 text-sm text-slate-200">
                        {rule.conditions.map((condition, conditionIndex) => (
                          <p key={condition.id ?? conditionIndex}>
                            {conditionIndex > 0 ? <span className="mr-2 text-xs uppercase text-muted">and</span> : null}
                            {describeCondition(condition)}
                          </p>
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          );
        })}
      </div>

      <section className="panel space-y-4 p-5">
        <div>
          <p className="text-lg font-semibold text-slate-100">Live monitors</p>
          <p className="text-sm text-muted">Get an alert whenever this strategy signals on a symbol’s live price stream.</p>
        </div>
        <CreateMonitorForm strategies={strategies.data ?? []} fixedStrategyId={data.id} />
        {ownMonitors.length > 0 ? <MonitorList monitors={ownMonitors} prices={prices} showStrategy={false} /> : null}
      </section>
    </PageContainer>
  );
}
