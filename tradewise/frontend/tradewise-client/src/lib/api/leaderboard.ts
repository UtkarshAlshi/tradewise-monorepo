import { apiFetch } from "@/lib/api/client";
import type { LeaderboardEntryResponse } from "@/types/leaderboard";

export function getLeaderboard(token: string) {
  return apiFetch<LeaderboardEntryResponse[]>("/api/leaderboard", {}, token);
}
