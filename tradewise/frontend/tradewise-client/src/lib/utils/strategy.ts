import type { Operator, StrategyCondition } from "@/types/strategy";

export const OPERATOR_LABELS: Record<Operator, string> = {
  GREATER_THAN: "is above",
  LESS_THAN: "is below",
  CROSSES_ABOVE: "crosses above",
  CROSSES_BELOW: "crosses below",
};

export function needsPeriod(indicator: string) {
  return indicator === "SMA" || indicator === "EMA" || indicator === "RSI";
}

function describeIndicator(indicator: string, params?: Record<string, string>) {
  if (!needsPeriod(indicator)) return indicator === "PRICE" ? "Price" : indicator;
  return `${indicator}(${params?.period ?? "?"})`;
}

export function describeCondition(condition: StrategyCondition) {
  const left = describeIndicator(condition.indicatorA, condition.indicatorAParams);
  const right =
    condition.indicatorBType === "VALUE"
      ? condition.indicatorBValue
      : describeIndicator(condition.indicatorBValue, condition.indicatorBParams);
  return `${left} ${OPERATOR_LABELS[condition.operator] ?? condition.operator} ${right}`;
}
