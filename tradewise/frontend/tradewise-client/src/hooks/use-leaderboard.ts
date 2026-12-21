"use client";

import { useQuery } from "@tanstack/react-query";
import { getLeaderboard } from "@/lib/api/leaderboard";
import { useAuthStore } from "@/store/auth-store";

export function useLeaderboard() {
  const token = useAuthStore((state) => state.token);
  return useQuery({
    queryKey: ["leaderboard"],
    queryFn: () => getLeaderboard(token!),
    enabled: Boolean(token),
    refetchInterval: 60_000,
  });
}
