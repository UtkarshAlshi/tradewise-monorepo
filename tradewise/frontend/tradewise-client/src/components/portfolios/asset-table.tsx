"use client";

import { Trash2 } from "lucide-react";
import type { PortfolioAssetResponse } from "@/types/portfolio";
import type { PriceMap } from "@/types/market";
import { formatCurrency, formatDateTime, formatNumber, formatPercent, toneClass } from "@/lib/utils/format";

type Props = {
  assets: PortfolioAssetResponse[];
  livePrices: PriceMap;
  onDelete: (asset: PortfolioAssetResponse) => void;
  deletingId?: string | null;
};

export function AssetTable({ assets, livePrices, onDelete, deletingId }: Props) {
  return (
    <div className="panel overflow-x-auto">
      <table className="min-w-full divide-y divide-border text-sm">
        <thead className="bg-slate-950/30 text-left text-muted">
          <tr>
            <th className="px-4 py-3 font-medium">Symbol</th>
            <th className="px-4 py-3 text-right font-medium">Quantity</th>
            <th className="px-4 py-3 text-right font-medium">Cost basis</th>
            <th className="px-4 py-3 text-right font-medium">Price</th>
            <th className="px-4 py-3 text-right font-medium">Market value</th>
            <th className="px-4 py-3 text-right font-medium">Unrealized P/L</th>
            <th className="px-4 py-3 font-medium">Purchased</th>
            <th className="px-4 py-3"><span className="sr-only">Actions</span></th>
          </tr>
        </thead>
        <tbody className="divide-y divide-border">
          {assets.map((asset) => {
            const quantity = Number(asset.quantity);
            const cost = quantity * Number(asset.purchasePrice);
            const price = livePrices[asset.symbol.toUpperCase()];
            const value = price !== undefined ? quantity * price : null;
            const pnl = value !== null ? value - cost : null;
            const pnlPercent = pnl !== null && cost > 0 ? (pnl / cost) * 100 : null;
            return (
              <tr key={asset.id} className="text-slate-200">
                <td className="px-4 py-3 font-medium">{asset.symbol}</td>
                <td className="px-4 py-3 text-right tabular-nums">{formatNumber(quantity, 6)}</td>
                <td className="px-4 py-3 text-right tabular-nums">
                  {formatCurrency(cost)}
                  <span className="block text-xs text-muted">@ {formatCurrency(asset.purchasePrice)}</span>
                </td>
                <td className="px-4 py-3 text-right tabular-nums">{price !== undefined ? formatCurrency(price) : <span className="text-muted">—</span>}</td>
                <td className="px-4 py-3 text-right tabular-nums">{value !== null ? formatCurrency(value) : <span className="text-muted">—</span>}</td>
                <td className={`px-4 py-3 text-right tabular-nums ${pnl === null ? "text-muted" : toneClass(pnl)}`}>
                  {pnl === null ? "—" : (
                    <>
                      {formatCurrency(pnl)}
                      {pnlPercent !== null ? <span className="block text-xs">{formatPercent(pnlPercent, { signed: true })}</span> : null}
                    </>
                  )}
                </td>
                <td className="px-4 py-3 text-muted">{formatDateTime(asset.purchaseDate)}</td>
                <td className="px-4 py-3 text-right">
                  <button
                    className="secondary-btn px-3"
                    type="button"
                    aria-label={`Delete ${asset.symbol}`}
                    onClick={() => onDelete(asset)}
                    disabled={deletingId === asset.id}
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
