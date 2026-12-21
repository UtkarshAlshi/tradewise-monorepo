package com.tradewise.notificationservice.service;

import com.tradewise.notificationservice.dto.strategy.StrategyDefinition;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RuleEvaluatorTest {

    static StrategyDefinition.Condition condition(String a, Map<String, String> aParams, String op,
                                                  String bType, String b, Map<String, String> bParams) {
        StrategyDefinition.Condition c = new StrategyDefinition.Condition();
        c.setIndicatorA(a);
        c.setIndicatorAParams(aParams);
        c.setOperator(op);
        c.setIndicatorBType(bType);
        c.setIndicatorBValue(b);
        c.setIndicatorBParams(bParams);
        return c;
    }

    static StrategyDefinition strategy(String action, StrategyDefinition.Condition... conditions) {
        StrategyDefinition.Rule rule = new StrategyDefinition.Rule();
        rule.setAction(action);
        rule.setConditions(List.of(conditions));
        StrategyDefinition def = new StrategyDefinition();
        def.setRules(List.of(rule));
        return def;
    }

    @Test
    void indicatorMath() {
        double[] values = {1, 2, 3, 4, 5};
        assertThat(RuleEvaluator.sma(values, 3)[4]).isEqualTo(4.0);
        assertThat(Double.isNaN(RuleEvaluator.sma(values, 3)[1])).isTrue();
        // EMA(3): seed 2 at index 2, k = 0.5 -> 3, 4
        assertThat(RuleEvaluator.ema(values, 3)[4]).isCloseTo(4.0, within(1e-9));
        // Monotonic rise -> RSI 100
        assertThat(RuleEvaluator.rsi(values, 2)[4]).isEqualTo(100.0);
        double[] mixed = {44.34, 44.09, 44.15, 43.61, 44.33, 44.83, 45.10, 45.42, 45.84, 46.08,
                45.89, 46.03, 45.61, 46.28, 46.28};
        // StockCharts' Wilder example: first RSI(14) value is 70.46
        assertThat(RuleEvaluator.rsi(mixed, 14)[14]).isCloseTo(70.46, within(0.1));
    }

    @Test
    void crossesAboveOnlyOnTheCrossingBar() {
        StrategyDefinition def = strategy("BUY",
                condition("PRICE", Map.of(), "CROSSES_ABOVE", "VALUE", "10", Map.of()));

        assertThat(RuleEvaluator.evaluate(def, List.of(9.0, 9.5, 11.0)).buy()).isTrue();
        assertThat(RuleEvaluator.evaluate(def, List.of(9.0, 11.0, 12.0)).buy()).isFalse();
    }

    @Test
    void returnsNullUntilEnoughHistory() {
        StrategyDefinition def = strategy("BUY",
                condition("RSI", Map.of("period", "14"), "LESS_THAN", "VALUE", "30", Map.of()));
        assertThat(RuleEvaluator.requiredBars(def)).isEqualTo(15);
        StrategyDefinition crossing = strategy("BUY",
                condition("PRICE", Map.of(), "CROSSES_ABOVE", "INDICATOR", "SMA", Map.of("period", "20")));
        assertThat(RuleEvaluator.requiredBars(crossing)).isEqualTo(21);
        assertThat(RuleEvaluator.evaluate(def, List.of(1.0, 2.0, 3.0))).isNull();
    }

    @Test
    void priceSeriesStoreBucketsTradesIntoBars() {
        PriceSeriesStore store = new PriceSeriesStore(60, 3, java.time.Clock.systemUTC());
        Instant t0 = Instant.parse("2024-01-01T00:00:00Z");
        store.record("IBM", 1, t0);
        store.record("IBM", 2, t0.plusSeconds(30));              // same bar, close updated
        assertThat(store.record("IBM", 3, t0.plusSeconds(61))).containsExactly(2.0, 3.0);
        store.record("IBM", 4, t0.plusSeconds(121));
        // max 3 bars kept (2 closed + current)
        assertThat(store.record("ibm", 5, t0.plusSeconds(181))).containsExactly(3.0, 4.0, 5.0);
    }
}
