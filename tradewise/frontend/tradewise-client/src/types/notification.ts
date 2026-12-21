export type NotificationItem = {
  id: number;
  type: string;
  message: string;
  symbol?: string | null;
  strategyId?: string | null;
  monitorId?: number | null;
  signal?: "BUY" | "SELL" | null;
  price?: number | null;
  read: boolean;
  createdAt: string;
};

export type NotificationSummary = {
  unreadNotifications: number;
  activeMonitors: number;
  pausedMonitors: number;
};

export type StrategyMonitor = {
  id: number;
  strategyId: string;
  strategyName: string;
  symbol: string;
  active: boolean;
  lastSignal?: "BUY" | "SELL" | null;
  lastTriggeredAt?: string | null;
  createdAt: string;
  barsCollected: number;
  barsRequired: number;
};

export type CreateMonitorRequest = {
  strategyId: string;
  symbol: string;
};
