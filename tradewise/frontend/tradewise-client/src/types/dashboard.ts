export type PortfolioGrowthPoint = {
  /** yyyy-MM */
  date: string;
  /** Cumulative amount invested up to and including this month. */
  value: number;
};

export type DashboardAnalyticsResponse = {
  totalBalance: number;
  totalInvested: number;
  unrealizedProfitLoss: number;
  balanceChangePercent: number;
  totalStrategies: number;
  activeStrategies: number;
  pausedStrategies: number;
  totalPortfolios: number;
  totalAssets: number;
  unreadNotifications: number;
  pricedAssets: number;
  portfolioGrowth: PortfolioGrowthPoint[];
};
