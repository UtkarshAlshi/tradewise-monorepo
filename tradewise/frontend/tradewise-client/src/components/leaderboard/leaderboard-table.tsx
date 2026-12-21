import type { LeaderboardEntryResponse } from "@/types/leaderboard";
import { formatCurrency, formatPercent, toneClass } from "@/lib/utils/format";
import { cn } from "@/lib/utils/cn";

export function LeaderboardTable({ entries }: { entries: LeaderboardEntryResponse[] }) {
  return (
    <div className="panel overflow-x-auto">
      <table className="min-w-full divide-y divide-border text-sm">
        <thead className="bg-slate-950/30 text-left text-muted">
          <tr>
            <th className="px-4 py-3 font-medium">Rank</th>
            <th className="px-4 py-3 font-medium">Portfolio</th>
            <th className="px-4 py-3 font-medium">Owner</th>
            <th className="px-4 py-3 text-right font-medium">Holdings</th>
            <th className="px-4 py-3 text-right font-medium">Invested</th>
            <th className="px-4 py-3 text-right font-medium">Market value</th>
            <th className="px-4 py-3 text-right font-medium">Return</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-border">
          {entries.map((entry) => (
            <tr key={`${entry.rank}-${entry.portfolioName}-${entry.userEmail}`} className={cn(entry.currentUser && "bg-brand/10")}>
              <td className="px-4 py-3 font-semibold text-slate-100">#{entry.rank}</td>
              <td className="px-4 py-3 text-slate-200">
                {entry.portfolioName}
                {entry.currentUser ? <span className="ml-2 rounded-full bg-brand/20 px-2 py-0.5 text-[10px] font-semibold text-brand">You</span> : null}
              </td>
              <td className="px-4 py-3 text-muted">{entry.userEmail}</td>
              <td className="px-4 py-3 text-right tabular-nums text-slate-200">{entry.assetCount}</td>
              <td className="px-4 py-3 text-right tabular-nums text-slate-200">{formatCurrency(entry.totalInvested)}</td>
              <td className="px-4 py-3 text-right tabular-nums text-slate-200">{formatCurrency(entry.marketValue)}</td>
              <td className={`px-4 py-3 text-right font-medium tabular-nums ${toneClass(entry.totalReturnPercent)}`}>
                {formatPercent(entry.totalReturnPercent, { signed: true })}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
