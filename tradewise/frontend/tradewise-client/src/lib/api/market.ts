import { apiFetch } from "@/lib/api/client";
import type { PriceMap } from "@/types/market";

/** Latest known prices for up to 25 symbols. Symbols the provider cannot price are omitted. */
export function getLatestPrices(symbols: string[], token: string) {
  const query = encodeURIComponent(symbols.join(","));
  return apiFetch<PriceMap>(`/api/market-data/prices?symbols=${query}`, {}, token);
}
