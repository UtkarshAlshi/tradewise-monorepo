"use client";

import { useState } from "react";
import { useMonitorActions } from "@/hooks/use-notifications";
import { toErrorMessage } from "@/lib/utils/errors";
import type { StrategyResponse } from "@/types/strategy";

const SYMBOL_PATTERN = /^[A-Za-z0-9.:_-]{1,20}$/;

type Props = {
  strategies: StrategyResponse[];
  /** Fix the strategy (e.g. on a strategy's own page). */
  fixedStrategyId?: string;
  onCreated?: () => void;
};

export function CreateMonitorForm({ strategies, fixedStrategyId, onCreated }: Props) {
  const { create } = useMonitorActions();
  const [strategyId, setStrategyId] = useState(fixedStrategyId ?? strategies[0]?.id ?? "");
  const [symbol, setSymbol] = useState("");
  const [localError, setLocalError] = useState<string | null>(null);

  function submit(event: React.FormEvent) {
    event.preventDefault();
    const normalized = symbol.trim().toUpperCase();
    const chosen = fixedStrategyId ?? strategyId;
    if (!chosen) return setLocalError("Choose a strategy");
    if (!SYMBOL_PATTERN.test(normalized)) return setLocalError("Enter a valid symbol, e.g. AAPL");
    setLocalError(null);
    create.mutate(
      { strategyId: chosen, symbol: normalized },
      {
        onSuccess: () => {
          setSymbol("");
          onCreated?.();
        },
      },
    );
  }

  return (
    <form noValidate onSubmit={submit} className="flex flex-col gap-3 md:flex-row md:items-end">
      {fixedStrategyId ? null : (
        <div className="md:w-72">
          <label className="field-label" htmlFor="monitor-strategy">Strategy</label>
          <select id="monitor-strategy" className="field-input" value={strategyId} onChange={(e) => setStrategyId(e.target.value)}>
            {strategies.length === 0 ? <option value="">No strategies yet</option> : null}
            {strategies.map((strategy) => (
              <option key={strategy.id} value={strategy.id}>{strategy.name}</option>
            ))}
          </select>
        </div>
      )}
      <div className="md:w-48">
        <label className="field-label" htmlFor="monitor-symbol">Symbol</label>
        <input
          id="monitor-symbol"
          className="field-input uppercase placeholder:normal-case"
          placeholder="e.g. AAPL"
          value={symbol}
          onChange={(e) => setSymbol(e.target.value)}
        />
      </div>
      <button className="primary-btn" type="submit" disabled={create.isPending || (!fixedStrategyId && strategies.length === 0)}>
        {create.isPending ? "Starting..." : "Start live monitor"}
      </button>
      {localError || create.isError ? (
        <p className="text-sm text-red-300 md:self-center">{localError ?? toErrorMessage(create.error)}</p>
      ) : null}
    </form>
  );
}
