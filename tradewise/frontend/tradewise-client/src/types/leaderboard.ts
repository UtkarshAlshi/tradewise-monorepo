export type LeaderboardEntryResponse = {
  rank: number;
  portfolioName: string;
  /** Masked by the server, e.g. "ut***@gmail.com". */
  userEmail: string;
  totalReturnPercent: number;
  totalInvested: number;
  marketValue: number;
  assetCount: number;
  currentUser: boolean;
};
