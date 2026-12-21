import type { PriceMap } from "@/types/market";
import type { PortfolioAssetResponse } from "@/types/portfolio";

export type HoldingsSummary = {
  assetCount: number;
  invested: number;
  /** Market value of the holdings that could be priced; null if none could. */
  marketValue: number | null;
  /** Cost basis of the holdings that could be priced (for a like-for-like P/L). */
  pricedCost: number;
  pricedCount: number;
};

export function summarizeHoldings(assets: PortfolioAssetResponse[], prices: PriceMap): HoldingsSummary {
  let invested = 0;
  let marketValue = 0;
  let pricedCost = 0;
  let pricedCount = 0;
  for (const asset of assets) {
    const quantity = Number(asset.quantity);
    const cost = quantity * Number(asset.purchasePrice);
    invested += cost;
    const price = prices[asset.symbol.toUpperCase()];
    if (price !== undefined) {
      marketValue += quantity * price;
      pricedCost += cost;
      pricedCount += 1;
    }
  }
  return { assetCount: assets.length, invested, marketValue: pricedCount > 0 ? marketValue : null, pricedCost, pricedCount };
}
