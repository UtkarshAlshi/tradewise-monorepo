export type BacktestRequest = {
  strategyId: string;
  symbol: string;
  startDate: string;
  endDate: string;
  initialCash: number;
};

export type BacktestTrade = {
  entryDate: string;
  entryPrice: number;
  exitDate: string;
  exitPrice: number;
  quantity: number;
  profitLoss: number;
  returnPercent: number;
  closedAtEnd: boolean;
};

export type EquityPoint = {
  date: string;
  equity: number;
  close: number;
};

export type BacktestReportResponse = {
  strategyName: string;
  symbol: string;
  startDate: string;
  endDate: string;
  barsAnalyzed: number;
  warmupBars: number;
  initialCash: number;
  finalEquity: number;
  totalTrades: number;
  winningTrades: number;
  losingTrades: number;
  totalProfitLoss: number;
  totalReturnPercent: number;
  winRatePercent: number;
  maxDrawdownPercent: number;
  buyAndHoldReturnPercent: number;
  exposurePercent: number;
  openPositionClosedAtEnd: boolean;
  trades: BacktestTrade[];
  equityCurve: EquityPoint[];
};
