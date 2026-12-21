"use client";

import { useMemo, useState } from "react";
import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { EmptyState } from "@/components/common/empty-state";
import { CreatePortfolioDialog } from "@/components/portfolios/create-portfolio-dialog";
import { PortfolioCard } from "@/components/portfolios/portfolio-card";
import { useAllAssets, useDeletePortfolio, usePortfolios } from "@/hooks/use-portfolios";
import { useLivePrices } from "@/hooks/use-live-prices";
import { summarizeHoldings } from "@/lib/utils/portfolio";
import { toErrorMessage } from "@/lib/utils/errors";

export default function PortfoliosPage() {
  const portfolios = usePortfolios();
  const assets = useAllAssets();
  const deletePortfolio = useDeletePortfolio();
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const symbols = useMemo(() => assets.data?.map((asset) => asset.symbol) ?? [], [assets.data]);
  const { prices } = useLivePrices(symbols);

  const statsByPortfolio = useMemo(() => {
    if (!assets.data) return undefined;
    const grouped = new Map<string, typeof assets.data>();
    assets.data.forEach((asset) => grouped.set(asset.portfolioId, [...(grouped.get(asset.portfolioId) ?? []), asset]));
    return grouped;
  }, [assets.data]);

  function handleDelete(id: string, name: string) {
    if (!window.confirm(`Delete portfolio "${name}" and all of its holdings? This cannot be undone.`)) return;
    setDeletingId(id);
    deletePortfolio.mutate(id, { onSettled: () => setDeletingId(null) });
  }

  return (
    <PageContainer className="space-y-6">
      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <h1 className="page-title">Portfolios</h1>
          <p className="page-subtitle">Create and manage asset baskets with live price visibility.</p>
        </div>
        <CreatePortfolioDialog />
      </div>

      {deletePortfolio.isError ? <ErrorState message={toErrorMessage(deletePortfolio.error)} /> : null}
      {portfolios.isLoading ? <LoadingState label="Loading portfolios..." /> : null}
      {portfolios.isError ? <ErrorState message={toErrorMessage(portfolios.error)} /> : null}
      {portfolios.data && portfolios.data.length === 0 ? (
        <EmptyState title="No portfolios yet" description="Create your first portfolio to start tracking assets." />
      ) : null}
      {portfolios.data && portfolios.data.length > 0 ? (
        <div className="grid gap-4 xl:grid-cols-2">
          {portfolios.data.map((portfolio) => (
            <PortfolioCard
              key={portfolio.id}
              portfolio={portfolio}
              stats={statsByPortfolio ? summarizeHoldings(statsByPortfolio.get(portfolio.id) ?? [], prices) : undefined}
              deleting={deletingId === portfolio.id}
              onDelete={() => handleDelete(portfolio.id, portfolio.name)}
            />
          ))}
        </div>
      ) : null}
    </PageContainer>
  );
}
