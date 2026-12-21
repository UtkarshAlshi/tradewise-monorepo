import { apiFetch } from "@/lib/api/client";
import type { CreateStrategyRequest, StrategyDetailResponse, StrategyResponse } from "@/types/strategy";

export function getStrategies(token: string) {
  return apiFetch<StrategyResponse[]>("/api/strategies", {}, token);
}

export function getStrategy(strategyId: string, token: string) {
  return apiFetch<StrategyDetailResponse>(`/api/strategies/${strategyId}`, {}, token);
}

export function createStrategy(payload: CreateStrategyRequest, token: string) {
  return apiFetch<StrategyResponse>("/api/strategies", { method: "POST", body: JSON.stringify(payload) }, token);
}

export function deleteStrategy(strategyId: string, token: string) {
  return apiFetch<void>(`/api/strategies/${strategyId}`, { method: "DELETE" }, token);
}
