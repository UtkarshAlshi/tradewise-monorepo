"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { ArrowLeft, Pencil, Trash2 } from "lucide-react";
import { PageContainer } from "@/components/common/page-container";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { EmptyState } from "@/components/common/empty-state";
import { StatCard } from "@/components/dashboard/stat-card";
import { AddAssetDialog } from "@/components/portfolios/add-asset-dialog";
import { AssetTable } from "@/components/portfolios/asset-table";
import { PortfolioForm } from "@/components/portfolios/portfolio-form";
import { useDeleteAsset, usePortfolioAssets } from "@/hooks/use-portfolio-assets";
import { useDeletePortfolio, usePortfolio, useUpdatePortfolio } from "@/hooks/use-portfolios";
import { useLivePrices } from "@/hooks/use-live-prices";
import { summarizeHoldings } from "@/lib/utils/portfolio";
import { formatCurrency, formatPercent, toneClass } from "@/lib/utils/format";
import { toErrorMessage } from "@/lib/utils/errors";
import { ApiError } from "@/lib/api/client";

export default function PortfolioDetailPage() {
  const router = useRouter();
  const params = useParams<{ portfolioId: string }>();
  const portfolioId = params.portfolioId;

  const portfolio = usePortfolio(portfolioId);
  const assets = usePortfolioAssets(portfolioId);
  const deleteAsset = useDeleteAsset(portfolioId);
  const updatePortfolio = useUpdatePortfolio(portfolioId);
  const deletePortfolio = useDeletePortfolio();
  const [editing, setEditing] = useState(false);
  const [deletingAssetId, setDeletingAssetId] = useState<string | null>(null);

  const symbols = useMemo(() => assets.data?.map((asset) => asset.symbol) ?? [], [assets.data]);
  const live = useLivePrices(symbols);
  const summary = useMemo(() => summarizeHoldings(assets.data ?? [], live.prices), [assets.data, live.prices]);

  if (portfolio.isLoading || assets.isLoading) return <PageContainer><LoadingState label="Loading portfolio..." /></PageContainer>;
  if (portfolio.isError) {
    const notFound = portfolio.error instanceof ApiError && (portfolio.error.status === 404 || portfolio.error.status === 403);
    return (
      <PageContainer className="space-y-4">
        <ErrorState message={notFound ? "Portfolio not found." : toErrorMessage(portfolio.error)} />
        <Link href="/portfolios" className="secondary-btn">Back to portfolios</Link>
      </PageContainer>
    );
  }
  if (!portfolio.data) return null;

  const pnl = summary.marketValue !== null ? summary.marketValue - summary.pricedCost : null;
  const pnlPercent = pnl !== null && summary.pricedCost > 0 ? (pnl / summary.pricedCost) * 100 : null;

  function handleDeletePortfolio() {
    if (!window.confirm(`Delete portfolio "${portfolio.data?.name}" and all of its holdings? This cannot be undone.`)) return;
    deletePortfolio.mutate(portfolioId, { onSuccess: () => router.replace("/portfolios") });
  }

  return (
    <PageContainer className="space-y-6">
      <Link href="/portfolios" className="inline-flex items-center gap-2 text-sm text-muted hover:text-slate-100">
        <ArrowLeft className="h-4 w-4" /> All portfolios
      </Link>

      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div className="min-w-0">
          <h1 className="page-title truncate">{portfolio.data.name}</h1>
          <p className="page-subtitle">{portfolio.data.description || "No description provided."}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button type="button" className="secondary-btn" onClick={() => setEditing((value) => !value)}>
            <Pencil className="mr-2 h-4 w-4" /> {editing ? "Cancel edit" : "Edit"}
          </button>
          <button type="button" className="secondary-btn" disabled={deletePortfolio.isPending} onClick={handleDeletePortfolio}>
            <Trash2 className="mr-2 h-4 w-4" /> Delete
          </button>
        </div>
      </div>

      {deletePortfolio.isError ? <ErrorState message={toErrorMessage(deletePortfolio.error)} /> : null}

      {editing ? (
        <div className="panel p-5">
          <PortfolioForm
            initialValues={{ name: portfolio.data.name, description: portfolio.data.description ?? "" }}
            submitLabel="Save changes"
            pendingLabel="Saving..."
            pending={updatePortfolio.isPending}
            error={updatePortfolio.error}
            onSubmit={(values) => updatePortfolio.mutate(values, { onSuccess: () => setEditing(false) })}
          />
        </div>
      ) : null}

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
        <StatCard title="Holdings" value={String(summary.assetCount)} />
        <StatCard title="Invested" value={formatCurrency(summary.invested)} />
        <StatCard
          title="Market value"
          value={summary.marketValue !== null ? formatCurrency(summary.marketValue) : "—"}
          hint={summary.pricedCount < summary.assetCount ? `${summary.pricedCount} of ${summary.assetCount} holdings priced` : undefined}
        />
        <StatCard
          title="Unrealized P/L"
          value={pnl !== null ? formatCurrency(pnl) : "—"}
          valueClassName={pnl !== null ? toneClass(pnl) : undefined}
          hint={pnlPercent !== null ? formatPercent(pnlPercent, { signed: true }) : undefined}
        />
      </div>

      <AddAssetDialog portfolioId={portfolioId} />

      {deleteAsset.isError ? <ErrorState message={toErrorMessage(deleteAsset.error)} /> : null}
      {assets.isError ? <ErrorState message={toErrorMessage(assets.error)} /> : null}

      {assets.data && assets.data.length > 0 ? (
        <>
          <AssetTable
            assets={assets.data}
            livePrices={live.prices}
            deletingId={deletingAssetId}
            onDelete={(asset) => {
              if (!window.confirm(`Remove ${asset.symbol} from this portfolio?`)) return;
              setDeletingAssetId(asset.id);
              deleteAsset.mutate(asset.id, { onSettled: () => setDeletingAssetId(null) });
            }}
          />
          <p className="text-xs text-muted">
            Prices stream live while markets are open and fall back to the latest quote otherwise. Symbols the market-data
            provider cannot price show “—”.
          </p>
        </>
      ) : assets.data ? (
        <EmptyState title="No assets yet" description="Add an asset to begin tracking this portfolio." />
      ) : null}
    </PageContainer>
  );
}
