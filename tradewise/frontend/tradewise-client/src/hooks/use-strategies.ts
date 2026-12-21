"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { createStrategy, deleteStrategy, getStrategies, getStrategy } from "@/lib/api/strategies";
import { deleteMonitor, getMonitors } from "@/lib/api/notifications";
import { useAuthStore } from "@/store/auth-store";
import type { CreateStrategyRequest } from "@/types/strategy";

export function useStrategies() {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["strategies"],
    queryFn: () => getStrategies(token!),
    enabled: Boolean(token),
  });
}

export function useStrategy(strategyId: string) {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["strategy", strategyId],
    queryFn: () => getStrategy(strategyId, token!),
    enabled: Boolean(token && strategyId),
    retry: false,
  });
}

export function useCreateStrategy() {
  const token = useAuthStore((state) => state.token);
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateStrategyRequest) => createStrategy(payload, token!),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["strategies"] });
      queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
  });
}

export function useDeleteStrategy() {
  const token = useAuthStore((state) => state.token);
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (strategyId: string) => {
      await deleteStrategy(strategyId, token!);
      // Monitors keep a snapshot of the rules, so stop the ones that belonged to this strategy.
      const monitors = await getMonitors(token!).catch(() => []);
      await Promise.allSettled(
        monitors.filter((monitor) => monitor.strategyId === strategyId).map((monitor) => deleteMonitor(monitor.id, token!)),
      );
    },
    onSuccess: (_, strategyId) => {
      queryClient.removeQueries({ queryKey: ["strategy", strategyId] });
      queryClient.invalidateQueries({ queryKey: ["strategies"] });
      queryClient.invalidateQueries({ queryKey: ["monitors"] });
      queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
  });
}
