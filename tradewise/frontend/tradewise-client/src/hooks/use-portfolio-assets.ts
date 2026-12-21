"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { addAsset, deleteAsset, getPortfolioAssets } from "@/lib/api/portfolios";
import { useAuthStore } from "@/store/auth-store";
import type { AddAssetRequest } from "@/types/portfolio";

function useInvalidateAssets(portfolioId: string) {
  const queryClient = useQueryClient();
  return () => {
    queryClient.invalidateQueries({ queryKey: ["portfolio-assets", portfolioId] });
    queryClient.invalidateQueries({ queryKey: ["all-assets"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    queryClient.invalidateQueries({ queryKey: ["leaderboard"] });
  };
}

export function usePortfolioAssets(portfolioId: string) {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["portfolio-assets", portfolioId],
    queryFn: () => getPortfolioAssets(portfolioId, token!),
    enabled: Boolean(token && portfolioId),
  });
}

export function useAddAsset(portfolioId: string) {
  const token = useAuthStore((state) => state.token);
  const invalidate = useInvalidateAssets(portfolioId);
  return useMutation({
    mutationFn: (payload: AddAssetRequest) => addAsset(portfolioId, payload, token!),
    onSuccess: invalidate,
  });
}

export function useDeleteAsset(portfolioId: string) {
  const token = useAuthStore((state) => state.token);
  const invalidate = useInvalidateAssets(portfolioId);
  return useMutation({
    mutationFn: (assetId: string) => deleteAsset(portfolioId, assetId, token!),
    onSuccess: invalidate,
  });
}
