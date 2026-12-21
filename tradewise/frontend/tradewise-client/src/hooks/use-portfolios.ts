"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  createPortfolio,
  deletePortfolio,
  getAllAssets,
  getPortfolio,
  getPortfolios,
  updatePortfolio,
} from "@/lib/api/portfolios";
import { useAuthStore } from "@/store/auth-store";
import type { CreatePortfolioRequest, UpdatePortfolioRequest } from "@/types/portfolio";

function useInvalidatePortfolios() {
  const queryClient = useQueryClient();
  return () => {
    queryClient.invalidateQueries({ queryKey: ["portfolios"] });
    queryClient.invalidateQueries({ queryKey: ["portfolio"] });
    queryClient.invalidateQueries({ queryKey: ["all-assets"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    queryClient.invalidateQueries({ queryKey: ["leaderboard"] });
  };
}

export function usePortfolios() {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["portfolios"],
    queryFn: () => getPortfolios(token!),
    enabled: Boolean(token),
  });
}

export function usePortfolio(portfolioId: string) {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["portfolio", portfolioId],
    queryFn: () => getPortfolio(portfolioId, token!),
    enabled: Boolean(token && portfolioId),
    retry: false,
  });
}

/** Every holding across all of the user's portfolios. */
export function useAllAssets() {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["all-assets"],
    queryFn: () => getAllAssets(token!),
    enabled: Boolean(token),
  });
}

export function useCreatePortfolio() {
  const token = useAuthStore((state) => state.token);
  const invalidate = useInvalidatePortfolios();
  return useMutation({
    mutationFn: (payload: CreatePortfolioRequest) => createPortfolio(payload, token!),
    onSuccess: invalidate,
  });
}

export function useUpdatePortfolio(portfolioId: string) {
  const token = useAuthStore((state) => state.token);
  const invalidate = useInvalidatePortfolios();
  return useMutation({
    mutationFn: (payload: UpdatePortfolioRequest) => updatePortfolio(portfolioId, payload, token!),
    onSuccess: invalidate,
  });
}

export function useDeletePortfolio() {
  const token = useAuthStore((state) => state.token);
  const invalidate = useInvalidatePortfolios();
  return useMutation({
    mutationFn: (portfolioId: string) => deletePortfolio(portfolioId, token!),
    onSuccess: invalidate,
  });
}
