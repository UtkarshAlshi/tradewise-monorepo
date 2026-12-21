"use client";

import { useMemo } from "react";
import Link from "next/link";
import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { StatCard } from "@/components/dashboard/stat-card";
import { PortfolioGrowthChart } from "@/components/dashboard/portfolio-growth-chart";
import { LivePriceChip } from "@/components/prices/live-price-chip";
import { useDashboard } from "@/hooks/use-dashboard";
import { useLeaderboard } from "@/hooks/use-leaderboard";
import { useAllAssets } from "@/hooks/use-portfolios";
import { useLivePrices } from "@/hooks/use-live-prices";
import { formatCurrency, formatPercent, toneClass } from "@/lib/utils/format";
import { toErrorMessage } from "@/lib/utils/errors";

const DEFAULT_WATCHLIST = ["IBM", "AAPL", "MSFT"];

export default function DashboardPage() {
  const dashboard = useDashboard();
  const leaderboard = useLeaderboard();
  const assets = useAllAssets();

  // Watch what the user holds; fall back to a few large caps for new accounts.
  const watchlist = useMemo(() => {
    const held = Array.from(new Set(assets.data?.map((asset) => asset.symbol.toUpperCase()) ?? []));
    return held.length > 0 ? held.slice(0, 12) : DEFAULT_WATCHLIST;
  }, [assets.data]);
  const live = useLivePrices(watchlist);

  if (dashboard.isLoading) return <PageContainer><LoadingState label="Loading dashboard..." /></PageContainer>;
  if (dashboard.isError || !dashboard.data) {
    return <PageContainer><ErrorState message={`Unable to load dashboard analytics. ${toErrorMessage(dashboard.error)}`} /></PageContainer>;
  }

  const data = dashboard.data;
  const unpriced = data.totalAssets - data.pricedAssets;

  return (
    <PageContainer className="space-y-6">
      <div>
        <h1 className="page-title">Dashboard</h1>
        <p className="page-subtitle">Your central workspace for portfolios, strategies, and backtests.</p>
      </div>

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
        <StatCard
          title="Portfolio value"
          value={formatCurrency(data.totalBalance)}
          hint={unpriced > 0 ? `${unpriced} holding${unpriced === 1 ? "" : "s"} valued at cost (no quote)` : `Across ${data.totalAssets} holding${data.totalAssets === 1 ? "" : "s"}`}
        />
        <StatCard
          title="Unrealized P/L"
          value={formatCurrency(data.unrealizedProfitLoss)}
          valueClassName={toneClass(data.unrealizedProfitLoss)}
          hint={`${formatPercent(data.balanceChangePercent, { signed: true })} on ${formatCurrency(data.totalInvested)} invested`}
        />
        <StatCard
          title="Strategies"
          value={String(data.totalStrategies)}
          hint={`${data.activeStrategies} live monitor${data.activeStrategies === 1 ? "" : "s"}${data.pausedStrategies > 0 ? ` · ${data.pausedStrategies} paused` : ""}`}
        />
        <StatCard
          title="Unread alerts"
          value={String(data.unreadNotifications)}
          hint={`${data.totalPortfolios} portfolio${data.totalPortfolios === 1 ? "" : "s"}`}
        />
      </div>

      <div className="grid gap-6 xl:grid-cols-[minmax(0,1.4fr)_minmax(0,0.8fr)]">
        <PortfolioGrowthChart data={data.portfolioGrowth} />
        <div className="space-y-6">
          <div className="panel p-5">
            <div className="mb-4 flex items-center justify-between">
              <p className="text-lg font-semibold text-slate-100">{assets.data && assets.data.length > 0 ? "Your holdings" : "Watchlist"}</p>
              <span className="text-xs text-muted">{live.status === "connected" ? "Streaming" : "Snapshot"}</span>
            </div>
            <div className="flex flex-wrap gap-3">
              {watchlist.map((symbol) => (
                <LivePriceChip key={symbol} symbol={symbol} price={live.prices[symbol]} live={live.isLive(symbol)} />
              ))}
            </div>
          </div>
          <div className="panel p-5">
            <div className="mb-4 flex items-center justify-between">
              <p className="text-lg font-semibold text-slate-100">Leaderboard preview</p>
              <Link href="/leaderboard" className="text-xs text-brand">View all</Link>
            </div>
            <div className="space-y-3">
              {leaderboard.isLoading ? <p className="text-sm text-muted">Loading…</p> : null}
              {leaderboard.isError ? <p className="text-sm text-red-300">{toErrorMessage(leaderboard.error)}</p> : null}
              {leaderboard.data && leaderboard.data.length === 0 ? (
                <p className="text-sm text-muted">No ranked portfolios yet.</p>
              ) : null}
              {leaderboard.data?.slice(0, 5).map((entry) => (
                <div
                  key={`${entry.rank}-${entry.portfolioName}-${entry.userEmail}`}
                  className={`flex items-center justify-between rounded-xl border px-4 py-3 ${entry.currentUser ? "border-brand/50 bg-brand/10" : "border-border bg-slate-950/30"}`}
                >
                  <div className="min-w-0">
                    <p className="truncate font-medium text-slate-100">#{entry.rank} {entry.portfolioName}</p>
                    <p className="text-xs text-muted">{entry.currentUser ? "You" : entry.userEmail}</p>
                  </div>
                  <p className={toneClass(entry.totalReturnPercent)}>{formatPercent(entry.totalReturnPercent, { signed: true })}</p>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </PageContainer>
  );
}
