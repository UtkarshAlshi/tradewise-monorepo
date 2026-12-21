package com.tradewise.backtestingservice.engine;

import com.tradewise.backtestingservice.dto.internal.InternalStrategyConditionResponse;
import com.tradewise.backtestingservice.dto.internal.InternalStrategyResponse;
import com.tradewise.backtestingservice.dto.internal.InternalStrategyRuleResponse;
import org.ta4j.core.BarSeries;
import org.ta4j.core.Indicator;
import org.ta4j.core.Rule;
import org.ta4j.core.indicators.EMAIndicator;
import org.ta4j.core.indicators.RSIIndicator;
import org.ta4j.core.indicators.SMAIndicator;
import org.ta4j.core.indicators.helpers.ClosePriceIndicator;
import org.ta4j.core.num.DecimalNum;
import org.ta4j.core.num.Num;
import org.ta4j.core.rules.BooleanRule;
import org.ta4j.core.rules.CrossedDownIndicatorRule;
import org.ta4j.core.rules.CrossedUpIndicatorRule;
import org.ta4j.core.rules.OverIndicatorRule;
import org.ta4j.core.rules.UnderIndicatorRule;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Translates a stored strategy definition into ta4j rules.
 * Conditions inside one rule are AND-ed; rules with the same action are OR-ed.
 */
public final class StrategyRuleFactory {

    public record CompiledStrategy(Rule entryRule, Rule exitRule, int unstableBars, boolean hasExitRule) {}

    private final ClosePriceIndicator closePrice;
    private final Map<String, Indicator<Num>> cache = new HashMap<>();
    private int maxPeriod = 0;

    private StrategyRuleFactory(BarSeries series) {
        this.closePrice = new ClosePriceIndicator(series);
    }

    public static CompiledStrategy compile(InternalStrategyResponse strategy, BarSeries series) {
        return new StrategyRuleFactory(series).build(strategy);
    }

    private CompiledStrategy build(InternalStrategyResponse strategy) {
        if (strategy.getRules() == null || strategy.getRules().isEmpty()) {
            throw new IllegalArgumentException("Strategy has no rules to backtest");
        }

        Rule entry = null;
        Rule exit = null;

        for (InternalStrategyRuleResponse rule : strategy.getRules()) {
            if (rule.getConditions() == null || rule.getConditions().isEmpty()) {
                continue;
            }

            Rule combined = null;
            for (InternalStrategyConditionResponse condition : rule.getConditions()) {
                Rule conditionRule = buildCondition(condition);
                combined = combined == null ? conditionRule : combined.and(conditionRule);
            }

            String action = requireNonBlank(rule.getAction(), "Rule action").toUpperCase(Locale.ROOT);
            switch (action) {
                case "BUY" -> entry = entry == null ? combined : entry.or(combined);
                case "SELL" -> exit = exit == null ? combined : exit.or(combined);
                default -> throw new IllegalArgumentException("Unsupported rule action: " + action);
            }
        }

        if (entry == null) {
            throw new IllegalArgumentException("Strategy must contain at least one BUY rule with conditions");
        }

        boolean hasExit = exit != null;
        return new CompiledStrategy(entry, hasExit ? exit : new BooleanRule(false), maxPeriod, hasExit);
    }

    private Rule buildCondition(InternalStrategyConditionResponse condition) {
        String operator = requireNonBlank(condition.getOperator(), "operator").toUpperCase(Locale.ROOT);
        String indicatorBType = requireNonBlank(condition.getIndicatorBType(), "indicatorBType").toUpperCase(Locale.ROOT);
        String indicatorBValue = requireNonBlank(condition.getIndicatorBValue(), "indicatorBValue");

        Indicator<Num> a = indicator(requireNonBlank(condition.getIndicatorA(), "indicatorA"), condition.getIndicatorAParams());

        if ("VALUE".equals(indicatorBType)) {
            Num threshold;
            try {
                threshold = DecimalNum.valueOf(new BigDecimal(indicatorBValue.trim()));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid numeric threshold: " + indicatorBValue);
            }
            return switch (operator) {
                case "GREATER_THAN" -> new OverIndicatorRule(a, threshold);
                case "LESS_THAN" -> new UnderIndicatorRule(a, threshold);
                case "CROSSES_ABOVE" -> new CrossedUpIndicatorRule(a, threshold);
                case "CROSSES_BELOW" -> new CrossedDownIndicatorRule(a, threshold);
                default -> throw new IllegalArgumentException("Unsupported operator: " + operator);
            };
        }

        if ("INDICATOR".equals(indicatorBType)) {
            Indicator<Num> b = indicator(indicatorBValue, condition.getIndicatorBParams());
            return switch (operator) {
                case "GREATER_THAN" -> new OverIndicatorRule(a, b);
                case "LESS_THAN" -> new UnderIndicatorRule(a, b);
                case "CROSSES_ABOVE" -> new CrossedUpIndicatorRule(a, b);
                case "CROSSES_BELOW" -> new CrossedDownIndicatorRule(a, b);
                default -> throw new IllegalArgumentException("Unsupported operator: " + operator);
            };
        }

        throw new IllegalArgumentException("Unsupported indicatorBType: " + indicatorBType);
    }

    private Indicator<Num> indicator(String rawName, Map<String, String> params) {
        String name = rawName.trim().toUpperCase(Locale.ROOT);
        Map<String, String> safeParams = params == null ? Collections.emptyMap() : new TreeMap<>(params);
        String key = "PRICE".equals(name) ? name : name + "|" + safeParams;

        Indicator<Num> cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        Indicator<Num> indicator = switch (name) {
            case "PRICE" -> closePrice;
            case "SMA" -> new SMAIndicator(closePrice, period(safeParams, name));
            case "EMA" -> new EMAIndicator(closePrice, period(safeParams, name));
            case "RSI" -> new RSIIndicator(closePrice, period(safeParams, name));
            default -> throw new IllegalArgumentException("Unsupported indicator: " + name);
        };
        cache.put(key, indicator);
        return indicator;
    }

    private int period(Map<String, String> params, String indicatorName) {
        String raw = params.get("period");
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(indicatorName + " requires a period");
        }
        int period;
        try {
            period = Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(indicatorName + " period must be an integer");
        }
        if (period <= 0) {
            throw new IllegalArgumentException(indicatorName + " period must be > 0");
        }
        maxPeriod = Math.max(maxPeriod, period);
        return period;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is missing in strategy definition");
        }
        return value.trim();
    }
}
