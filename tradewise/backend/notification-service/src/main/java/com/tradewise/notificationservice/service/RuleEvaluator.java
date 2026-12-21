package com.tradewise.notificationservice.service;

import com.tradewise.notificationservice.dto.strategy.StrategyDefinition;
import com.tradewise.notificationservice.dto.strategy.StrategyDefinition.Condition;
import com.tradewise.notificationservice.dto.strategy.StrategyDefinition.Rule;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Evaluates strategy rules on a series of close prices (oldest first), using the same
 * semantics as the backtester: conditions in a rule are AND-ed, rules with the same action
 * are OR-ed, and indicators are PRICE, SMA, EMA and Wilder's RSI on closes.
 */
public final class RuleEvaluator {

    public record Signals(boolean buy, boolean sell) {}

    private final double[] closes;
    private final Map<String, double[]> cache = new HashMap<>();

    private RuleEvaluator(List<Double> closes) {
        this.closes = closes.stream().mapToDouble(Double::doubleValue).toArray();
    }

    /** Signals on the latest close, or {@code null} if there is not enough history yet. */
    public static Signals evaluate(StrategyDefinition strategy, List<Double> closes) {
        if (closes.size() < requiredBars(strategy)) {
            return null;
        }
        RuleEvaluator evaluator = new RuleEvaluator(closes);
        int last = closes.size() - 1;
        boolean buy = false;
        boolean sell = false;
        for (Rule rule : strategy.getRules()) {
            if (rule.getConditions() == null || rule.getConditions().isEmpty()) {
                continue;
            }
            boolean satisfied = rule.getConditions().stream().allMatch(c -> evaluator.isSatisfied(c, last));
            if ("BUY".equalsIgnoreCase(rule.getAction())) {
                buy |= satisfied;
            } else if ("SELL".equalsIgnoreCase(rule.getAction())) {
                sell |= satisfied;
            }
        }
        return new Signals(buy, sell);
    }

    /** Closes needed before every condition can be evaluated on the latest bar. */
    public static int requiredBars(StrategyDefinition strategy) {
        int required = 1;
        for (Rule rule : strategy.getRules()) {
            if (rule.getConditions() == null) continue;
            for (Condition c : rule.getConditions()) {
                int needed = barsFor(c.getIndicatorA(), c.getIndicatorAParams());
                if ("INDICATOR".equalsIgnoreCase(c.getIndicatorBType())) {
                    needed = Math.max(needed, barsFor(c.getIndicatorBValue(), c.getIndicatorBParams()));
                }
                String op = c.getOperator() == null ? "" : c.getOperator().toUpperCase(Locale.ROOT);
                if (op.startsWith("CROSSES")) {
                    needed += 1; // also needs the previous bar's value
                }
                required = Math.max(required, needed);
            }
        }
        return required;
    }

    private static int barsFor(String indicator, Map<String, String> params) {
        int period = periodOf(indicator, params);
        // RSI(n) needs n price changes, i.e. n + 1 closes.
        return indicator != null && "RSI".equalsIgnoreCase(indicator.trim()) ? period + 1 : period;
    }

    private boolean isSatisfied(Condition c, int i) {
        double[] a = series(c.getIndicatorA(), c.getIndicatorAParams());
        String operator = c.getOperator() == null ? "" : c.getOperator().toUpperCase(Locale.ROOT);

        double bNow;
        double bPrev;
        if ("VALUE".equalsIgnoreCase(c.getIndicatorBType())) {
            bNow = bPrev = Double.parseDouble(c.getIndicatorBValue().trim());
        } else {
            double[] b = series(c.getIndicatorBValue(), c.getIndicatorBParams());
            bNow = b[i];
            bPrev = i > 0 ? b[i - 1] : Double.NaN;
        }
        double aNow = a[i];
        double aPrev = i > 0 ? a[i - 1] : Double.NaN;

        if (Double.isNaN(aNow) || Double.isNaN(bNow)) {
            return false;
        }

        return switch (operator) {
            case "GREATER_THAN" -> aNow > bNow;
            case "LESS_THAN" -> aNow < bNow;
            case "CROSSES_ABOVE" -> !Double.isNaN(aPrev) && !Double.isNaN(bPrev) && aPrev <= bPrev && aNow > bNow;
            case "CROSSES_BELOW" -> !Double.isNaN(aPrev) && !Double.isNaN(bPrev) && aPrev >= bPrev && aNow < bNow;
            default -> false;
        };
    }

    private double[] series(String rawName, Map<String, String> params) {
        String name = rawName == null ? "" : rawName.trim().toUpperCase(Locale.ROOT);
        int period = periodOf(name, params);
        return cache.computeIfAbsent(name + "|" + period, key -> switch (name) {
            case "PRICE" -> closes.clone();
            case "SMA" -> sma(closes, period);
            case "EMA" -> ema(closes, period);
            case "RSI" -> rsi(closes, period);
            default -> throw new IllegalArgumentException("Unsupported indicator: " + name);
        });
    }

    private static int periodOf(String indicator, Map<String, String> params) {
        if (indicator == null || "PRICE".equalsIgnoreCase(indicator.trim())) {
            return 1;
        }
        try {
            int p = Integer.parseInt(params == null ? "" : params.getOrDefault("period", "").trim());
            return Math.max(1, p);
        } catch (NumberFormatException e) {
            return 14;
        }
    }

    static double[] sma(double[] values, int period) {
        double[] out = filledNaN(values.length);
        double sum = 0;
        for (int i = 0; i < values.length; i++) {
            sum += values[i];
            if (i >= period) {
                sum -= values[i - period];
            }
            if (i >= period - 1) {
                out[i] = sum / period;
            }
        }
        return out;
    }

    static double[] ema(double[] values, int period) {
        double[] out = filledNaN(values.length);
        if (values.length < period) {
            return out;
        }
        double k = 2.0 / (period + 1);
        double seed = 0;
        for (int i = 0; i < period; i++) {
            seed += values[i];
        }
        out[period - 1] = seed / period;
        for (int i = period; i < values.length; i++) {
            out[i] = values[i] * k + out[i - 1] * (1 - k);
        }
        return out;
    }

    /** Wilder's RSI. */
    static double[] rsi(double[] values, int period) {
        double[] out = filledNaN(values.length);
        if (values.length <= period) {
            return out;
        }
        double gain = 0;
        double loss = 0;
        for (int i = 1; i <= period; i++) {
            double change = values[i] - values[i - 1];
            gain += Math.max(change, 0);
            loss += Math.max(-change, 0);
        }
        double avgGain = gain / period;
        double avgLoss = loss / period;
        out[period] = toRsi(avgGain, avgLoss);
        for (int i = period + 1; i < values.length; i++) {
            double change = values[i] - values[i - 1];
            avgGain = (avgGain * (period - 1) + Math.max(change, 0)) / period;
            avgLoss = (avgLoss * (period - 1) + Math.max(-change, 0)) / period;
            out[i] = toRsi(avgGain, avgLoss);
        }
        return out;
    }

    private static double toRsi(double avgGain, double avgLoss) {
        if (avgLoss == 0) {
            return avgGain == 0 ? 50 : 100;
        }
        double rs = avgGain / avgLoss;
        return 100 - 100 / (1 + rs);
    }

    private static double[] filledNaN(int length) {
        double[] out = new double[length];
        java.util.Arrays.fill(out, Double.NaN);
        return out;
    }
}
