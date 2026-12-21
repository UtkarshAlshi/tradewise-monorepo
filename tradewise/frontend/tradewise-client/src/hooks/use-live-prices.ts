"use client";

import { useEffect, useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { getLatestPrices } from "@/lib/api/market";
import { useAuthStore } from "@/store/auth-store";
import { useLivePricesStore } from "@/store/live-prices-store";
import type { PriceMap } from "@/types/market";

const MAX_BATCH = 25;

export function normalizeSymbols(symbols: string[]) {
  return Array.from(new Set(symbols.map((symbol) => symbol.trim().toUpperCase()).filter(Boolean))).sort();
}

/**
 * Prices for a set of symbols: a REST snapshot first, then streamed updates over the
 * shared WebSocket connection (see RealtimeProvider).
 */
export function useLivePrices(symbols: string[]) {
  const token = useAuthStore((state) => state.token);
  const key = normalizeSymbols(symbols).join(",");
  const tracked = useMemo(() => (key ? key.split(",") : []), [key]);

  const retain = useLivePricesStore((state) => state.retain);
  const release = useLivePricesStore((state) => state.release);
  const status = useLivePricesStore((state) => state.status);
  const live = useLivePricesStore((state) => state.prices);

  useEffect(() => {
    if (tracked.length === 0) return;
    retain(tracked);
    return () => release(tracked);
  }, [tracked, retain, release]);

  const snapshot = useQuery({
    queryKey: ["prices", key],
    enabled: Boolean(token && tracked.length > 0),
    staleTime: 60_000,
    queryFn: async () => {
      const merged: PriceMap = {};
      for (let i = 0; i < tracked.length; i += MAX_BATCH) {
        Object.assign(merged, await getLatestPrices(tracked.slice(i, i + MAX_BATCH), token!));
      }
      return merged;
    },
  });

  const prices = useMemo(() => {
    const result: PriceMap = {};
    tracked.forEach((symbol) => {
      const value = live[symbol] ?? snapshot.data?.[symbol];
      if (value !== undefined) result[symbol] = Number(value);
    });
    return result;
  }, [tracked, live, snapshot.data]);

  return {
    prices,
    trackedSymbols: tracked,
    status,
    isLoading: snapshot.isLoading,
    isLive: (symbol: string) => live[symbol.toUpperCase()] !== undefined,
  };
}
