"use client";

import { create } from "zustand";
import type { PriceMap } from "@/types/market";

type ConnectionStatus = "idle" | "connecting" | "connected" | "disconnected";

type LivePricesState = {
  /** Latest streamed price per symbol. */
  prices: PriceMap;
  /** How many mounted components are interested in each symbol. */
  watchers: Record<string, number>;
  status: ConnectionStatus;
  retain: (symbols: string[]) => void;
  release: (symbols: string[]) => void;
  setPrice: (symbol: string, price: number) => void;
  setStatus: (status: ConnectionStatus) => void;
  reset: () => void;
};

export const useLivePricesStore = create<LivePricesState>((set) => ({
  prices: {},
  watchers: {},
  status: "idle",
  retain: (symbols) =>
    set((state) => {
      const watchers = { ...state.watchers };
      symbols.forEach((symbol) => {
        watchers[symbol] = (watchers[symbol] ?? 0) + 1;
      });
      return { watchers };
    }),
  release: (symbols) =>
    set((state) => {
      const watchers = { ...state.watchers };
      symbols.forEach((symbol) => {
        const next = (watchers[symbol] ?? 0) - 1;
        if (next > 0) watchers[symbol] = next;
        else delete watchers[symbol];
      });
      return { watchers };
    }),
  setPrice: (symbol, price) => set((state) => ({ prices: { ...state.prices, [symbol]: price } })),
  setStatus: (status) => set({ status }),
  reset: () => set({ prices: {}, status: "idle" }),
}));
