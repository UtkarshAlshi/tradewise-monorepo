"use client";

import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { EmptyState } from "@/components/common/empty-state";
import { LeaderboardTable } from "@/components/leaderboard/leaderboard-table";
import { useLeaderboard } from "@/hooks/use-leaderboard";
import { toErrorMessage } from "@/lib/utils/errors";

export default function LeaderboardPage() {
  const leaderboard = useLeaderboard();

  return (
    <PageContainer className="space-y-6">
      <div>
        <h1 className="page-title">Leaderboard</h1>
        <p className="page-subtitle">
          Portfolios ranked by unrealized return on their priced holdings. Rankings refresh every minute; owner emails are masked.
        </p>
      </div>
      {leaderboard.isLoading ? <LoadingState label="Loading leaderboard..." /> : null}
      {leaderboard.isError ? <ErrorState message={toErrorMessage(leaderboard.error)} /> : null}
      {leaderboard.data && leaderboard.data.length === 0 ? (
        <EmptyState title="No leaderboard data yet" description="Portfolios appear here once they hold at least one asset that can be priced." />
      ) : null}
      {leaderboard.data && leaderboard.data.length > 0 ? <LeaderboardTable entries={leaderboard.data} /> : null}
    </PageContainer>
  );
}
