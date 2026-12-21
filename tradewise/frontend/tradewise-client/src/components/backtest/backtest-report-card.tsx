import { MetricCard } from "@/components/backtest/metric-card";
import { EmptyState } from "@/components/common/empty-state";
import { LineChart } from "@/components/charts/line-chart";
import type { BacktestReportResponse } from "@/types/backtest";
import { formatCurrency, formatDate, formatNumber, formatPercent, toneClass, toneOf } from "@/lib/utils/format";

export function BacktestReportCard({ report }: { report: BacktestReportResponse | null }) {
  if (!report) {
    return <EmptyState title="No backtest run yet" description="Choose a strategy and run a backtest to see performance metrics." />;
  }

  const initialCash = Number(report.initialCash);
  const firstClose = report.equityCurve.length > 0 ? Number(report.equityCurve[0].close) : 0;
  // Buy & hold scaled to the same starting cash, for a like-for-like comparison.
  const buyHold = report.equityCurve.map((point) => (firstClose > 0 ? (Number(point.close) / firstClose) * initialCash : NaN));
  const beatMarket = Number(report.totalReturnPercent) - Number(report.buyAndHoldReturnPercent);

  return (
    <div className="min-w-0 space-y-6">
      <div className="panel p-5">
        <div className="mb-6 flex flex-col gap-1 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="text-xl font-semibold text-slate-100">Backtest report</p>
            <p className="text-sm text-muted">
              {report.strategyName} · {report.symbol} · {formatDate(report.startDate)} – {formatDate(report.endDate)}
            </p>
          </div>
          <p className="text-xs text-muted">
            {report.barsAnalyzed} daily bars{report.warmupBars > 0 ? ` (first ${report.warmupBars} used for indicator warm-up)` : ""}
          </p>
        </div>
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <MetricCard title="Final equity" value={formatCurrency(report.finalEquity)} />
          <MetricCard title="Profit / Loss" value={formatCurrency(report.totalProfitLoss)} tone={toneOf(report.totalProfitLoss)} />
          <MetricCard title="Return" value={formatPercent(report.totalReturnPercent, { signed: true })} tone={toneOf(report.totalReturnPercent)} />
          <MetricCard
            title="Buy & hold"
            value={formatPercent(report.buyAndHoldReturnPercent, { signed: true })}
            hint={`Strategy ${beatMarket >= 0 ? "beat" : "lagged"} by ${formatPercent(Math.abs(beatMarket))}`}
          />
          <MetricCard title="Trades" value={String(report.totalTrades)} hint={`${report.winningTrades} won · ${report.losingTrades} lost`} />
          <MetricCard title="Win rate" value={formatPercent(report.winRatePercent)} />
          <MetricCard title="Max drawdown" value={formatPercent(report.maxDrawdownPercent)} tone={Number(report.maxDrawdownPercent) > 0 ? "negative" : "neutral"} />
          <MetricCard title="Time in market" value={formatPercent(report.exposurePercent)} />
        </div>
        {report.openPositionClosedAtEnd ? (
          <p className="mt-4 text-xs text-amber-300">
            A position was still open on the last day and was closed at that day’s close to compute the result.
          </p>
        ) : null}
      </div>

      {report.equityCurve.length > 1 ? (
        <div className="panel p-5">
          <p className="mb-1 text-lg font-semibold text-slate-100">Equity curve</p>
          <p className="mb-4 text-sm text-muted">Account value over time versus simply buying and holding {report.symbol}.</p>
          <LineChart
            ariaLabel={`Equity curve for ${report.strategyName} on ${report.symbol}`}
            labels={report.equityCurve.map((point) => point.date)}
            formatValue={(value) => formatCurrency(value)}
            series={[
              { label: "Strategy", color: "#5B8CFF", values: report.equityCurve.map((point) => Number(point.equity)) },
              { label: "Buy & hold", color: "#94A3B8", values: buyHold, dashed: true },
            ]}
          />
        </div>
      ) : null}

      <div className="panel overflow-x-auto">
        <div className="p-5 pb-3">
          <p className="text-lg font-semibold text-slate-100">Trades</p>
        </div>
        {report.trades.length === 0 ? (
          <p className="px-5 pb-5 text-sm text-muted">The BUY rule never triggered in this period, so no trades were made.</p>
        ) : (
          <table className="min-w-full divide-y divide-border text-sm">
            <thead className="bg-slate-950/30 text-left text-muted">
              <tr>
                <th className="px-4 py-3 font-medium">#</th>
                <th className="px-4 py-3 font-medium">Entry</th>
                <th className="px-4 py-3 font-medium">Exit</th>
                <th className="px-4 py-3 text-right font-medium">Quantity</th>
                <th className="px-4 py-3 text-right font-medium">P/L</th>
                <th className="px-4 py-3 text-right font-medium">Return</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {report.trades.map((trade, index) => (
                <tr key={`${trade.entryDate}-${index}`} className="text-slate-200">
                  <td className="px-4 py-3 text-muted">{index + 1}</td>
                  <td className="px-4 py-3">
                    {formatDate(trade.entryDate)}
                    <span className="block text-xs text-muted">@ {formatCurrency(trade.entryPrice)}</span>
                  </td>
                  <td className="px-4 py-3">
                    {formatDate(trade.exitDate)}
                    <span className="block text-xs text-muted">
                      @ {formatCurrency(trade.exitPrice)}{trade.closedAtEnd ? " · closed at end" : ""}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right tabular-nums">{formatNumber(trade.quantity, 6)}</td>
                  <td className={`px-4 py-3 text-right tabular-nums ${toneClass(trade.profitLoss)}`}>{formatCurrency(trade.profitLoss)}</td>
                  <td className={`px-4 py-3 text-right tabular-nums ${toneClass(trade.returnPercent)}`}>
                    {formatPercent(trade.returnPercent, { signed: true })}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
