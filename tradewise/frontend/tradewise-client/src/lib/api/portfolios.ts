import { apiFetch } from "@/lib/api/client";
import type {
  AddAssetRequest,
  CreatePortfolioRequest,
  PortfolioAssetResponse,
  PortfolioResponse,
  UpdatePortfolioRequest,
} from "@/types/portfolio";

const json = (method: string, payload: unknown): RequestInit => ({ method, body: JSON.stringify(payload) });

export function getPortfolios(token: string) {
  return apiFetch<PortfolioResponse[]>("/api/portfolios", {}, token);
}

export function getPortfolio(portfolioId: string, token: string) {
  return apiFetch<PortfolioResponse>(`/api/portfolios/${portfolioId}`, {}, token);
}

export function createPortfolio(payload: CreatePortfolioRequest, token: string) {
  return apiFetch<PortfolioResponse>("/api/portfolios", json("POST", payload), token);
}

export function updatePortfolio(portfolioId: string, payload: UpdatePortfolioRequest, token: string) {
  return apiFetch<PortfolioResponse>(`/api/portfolios/${portfolioId}`, json("PUT", payload), token);
}

export function deletePortfolio(portfolioId: string, token: string) {
  return apiFetch<void>(`/api/portfolios/${portfolioId}`, { method: "DELETE" }, token);
}

export function getAllAssets(token: string) {
  return apiFetch<PortfolioAssetResponse[]>("/api/portfolios/assets", {}, token);
}

export function getPortfolioAssets(portfolioId: string, token: string) {
  return apiFetch<PortfolioAssetResponse[]>(`/api/portfolios/${portfolioId}/assets`, {}, token);
}

export function addAsset(portfolioId: string, payload: AddAssetRequest, token: string) {
  return apiFetch<PortfolioAssetResponse>(`/api/portfolios/${portfolioId}/assets`, json("POST", payload), token);
}

export function deleteAsset(portfolioId: string, assetId: string, token: string) {
  return apiFetch<void>(`/api/portfolios/${portfolioId}/assets/${assetId}`, { method: "DELETE" }, token);
}
