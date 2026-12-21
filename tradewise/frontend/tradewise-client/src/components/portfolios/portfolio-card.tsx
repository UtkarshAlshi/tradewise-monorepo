"use client";

import Link from "next/link";
import { ArrowRight, Trash2 } from "lucide-react";
import type { PortfolioResponse } from "@/types/portfolio";
import { formatCurrency, formatDateTime, formatPercent, toneClass } from "@/lib/utils/format";

export type PortfolioStats = {
  assetCount: number;
  invested: number;
  /** null when no holding could be priced. */
  marketValue: number | null;
};

type Props = {
  portfolio: PortfolioResponse;
  stats?: PortfolioStats;
  onDelete: () => void;
  deleting?: boolean;
};

export function PortfolioCard({ portfolio, stats, onDelete, deleting }: Props) {
  const pnl = stats && stats.marketValue !== null ? stats.marketValue - stats.invested : null;
  const pnlPercent = pnl !== null && stats && stats.invested > 0 ? (pnl / stats.invested) * 100 : null;

  return (
    <div className="panel flex flex-col p-5">
      <div className="mb-4 flex items-start justify-between gap-4">
        <div className="min-w-0">
          <p className="truncate text-lg font-semibold text-slate-100">{portfolio.name}</p>
          <p className="mt-1 text-sm text-muted">{portfolio.description || "No description provided."}</p>
        </div>
        <span className="shrink-0 rounded-full border border-border px-3 py-1 text-xs text-muted">{formatDateTime(portfolio.createdAt)}</span>
      </div>
      {stats ? (
        <dl className="mb-4 grid grid-cols-3 gap-3 text-sm">
          <div>
            <dt className="text-xs text-muted">Holdings</dt>
            <dd className="text-slate-100">{stats.assetCount}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Invested</dt>
            <dd className="text-slate-100">{formatCurrency(stats.invested)}</dd>
          </div>
          <div>
            <dt className="text-xs text-muted">Unrealized P/L</dt>
            <dd className={pnl === null ? "text-muted" : toneClass(pnl)}>
              {pnl === null ? "—" : `${formatCurrency(pnl)}${pnlPercent !== null ? ` (${formatPercent(pnlPercent, { signed: true })})` : ""}`}
            </dd>
          </div>
        </dl>
      ) : null}
      <div className="mt-auto flex gap-2">
        <Link href={`/portfolios/${portfolio.id}`} className="secondary-btn">
          Open portfolio
          <ArrowRight className="ml-2 h-4 w-4" />
        </Link>
        <button type="button" className="secondary-btn px-3" aria-label={`Delete ${portfolio.name}`} title="Delete portfolio" disabled={deleting} onClick={onDelete}>
          <Trash2 className="h-4 w-4" />
        </button>
      </div>
    </div>
  );
}
