export type Indicator = "PRICE" | "SMA" | "EMA" | "RSI";
export type Operator = "GREATER_THAN" | "LESS_THAN" | "CROSSES_ABOVE" | "CROSSES_BELOW";

export type StrategyCondition = {
  id?: number;
  indicatorA: Indicator;
  indicatorAParams: Record<string, string>;
  operator: Operator;
  indicatorBType: "VALUE" | "INDICATOR";
  indicatorBValue: string;
  indicatorBParams: Record<string, string>;
};

export type StrategyRule = {
  id?: number;
  action: "BUY" | "SELL";
  conditions: StrategyCondition[];
};

export type CreateStrategyRequest = {
  name: string;
  description?: string;
  rules: StrategyRule[];
};

export type StrategyResponse = {
  id: string;
  name: string;
  description?: string | null;
  createdAt: string;
  userEmail: string;
  buyRules: number;
  sellRules: number;
  totalConditions: number;
};

export type StrategyDetailResponse = {
  id: string;
  name: string;
  description?: string | null;
  createdAt: string;
  userEmail: string;
  rules: StrategyRule[];
};
