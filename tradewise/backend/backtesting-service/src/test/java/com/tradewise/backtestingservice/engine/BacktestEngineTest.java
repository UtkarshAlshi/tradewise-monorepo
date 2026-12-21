package com.tradewise.backtestingservice.engine;

import com.tradewise.backtestingservice.dto.internal.InternalStrategyConditionResponse;
import com.tradewise.backtestingservice.dto.internal.InternalStrategyResponse;
import com.tradewise.backtestingservice.dto.internal.InternalStrategyRuleResponse;
import com.tradewise.backtestingservice.dto.response.BacktestReportResponse;
import org.junit.jupiter.api.Test;
import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseBarSeries;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BacktestEngineTest {

    private static BarSeries series(double... closes) {
        BaseBarSeries series = new BaseBarSeries("TEST");
        ZonedDateTime day = ZonedDateTime.of(2024, 1, 1, 16, 0, 0, 0, ZoneId.of("America/New_York"));
        for (double close : closes) {
            series.addBar(Duration.ofDays(1), day, close, close, close, close, 1000);
            day = day.plusDays(1);
        }
        return series;
    }

    private static InternalStrategyConditionResponse priceVs(String operator, String value) {
        return new InternalStrategyConditionResponse(null, "PRICE", Map.of(), operator, "VALUE", value, Map.of());
    }

    private static InternalStrategyResponse strategy(InternalStrategyRuleResponse... rules) {
        return new InternalStrategyResponse(null, "Test", null, "me@example.com", null, List.of(rules));
    }

    @Test
    void buysWithAvailableCashAndCompoundsAcrossTrades() {
        // Buy when price < 11, sell when price > 14.
        BarSeries series = series(10, 15, 10, 12);
        InternalStrategyResponse def = strategy(
                new InternalStrategyRuleResponse(1L, "BUY", List.of(priceVs("LESS_THAN", "11"))),
                new InternalStrategyRuleResponse(2L, "SELL", List.of(priceVs("GREATER_THAN", "14"))));

        StrategyRuleFactory.CompiledStrategy compiled = StrategyRuleFactory.compile(def, series);
        BacktestReportResponse report = BacktestEngine.run("Test", "TEST", series,
                compiled.entryRule(), compiled.exitRule(), compiled.unstableBars(), new BigDecimal("1000"));

        // Trade 1: 100 @10 -> sell @15 = 1500. Trade 2: 150 @10 -> force close @12 = 1800.
        assertThat(report.getTotalTrades()).isEqualTo(2);
        assertThat(report.getFinalEquity()).isEqualByComparingTo("1800");
        assertThat(report.getTotalProfitLoss()).isEqualByComparingTo("800");
        assertThat(report.getTotalReturnPercent()).isEqualByComparingTo("80");
        assertThat(report.getWinRatePercent()).isEqualByComparingTo("100");
        assertThat(report.getTrades().get(1).getQuantity()).isEqualByComparingTo("150");
        assertThat(report.getTrades().get(1).isClosedAtEnd()).isTrue();
        assertThat(report.isOpenPositionClosedAtEnd()).isTrue();
        assertThat(report.getBuyAndHoldReturnPercent()).isEqualByComparingTo("20");
        // Equity: 1000, 1500, 1500, 1800 -> no drawdown
        assertThat(report.getMaxDrawdownPercent()).isEqualByComparingTo("0");
        assertThat(report.getEquityCurve()).hasSize(4);
    }

    @Test
    void sellRuleOnTheLastBarIsARegularExit() {
        BarSeries series = series(10, 20);
        InternalStrategyResponse def = strategy(
                new InternalStrategyRuleResponse(1L, "BUY", List.of(priceVs("LESS_THAN", "11"))),
                new InternalStrategyRuleResponse(2L, "SELL", List.of(priceVs("GREATER_THAN", "14"))));
        StrategyRuleFactory.CompiledStrategy compiled = StrategyRuleFactory.compile(def, series);

        BacktestReportResponse report = BacktestEngine.run("T", "T", series,
                compiled.entryRule(), compiled.exitRule(), compiled.unstableBars(), new BigDecimal("100"));
        assertThat(report.getTrades()).singleElement().satisfies(t -> assertThat(t.isClosedAtEnd()).isFalse());
        assertThat(report.isOpenPositionClosedAtEnd()).isFalse();
    }

    @Test
    void measuresDrawdownFromEquityPeak() {
        // Buy at 100, price drops to 50 then recovers to 80, no sell rule.
        BarSeries series = series(100, 120, 60, 80);
        InternalStrategyResponse def = strategy(
                new InternalStrategyRuleResponse(1L, "BUY", List.of(priceVs("GREATER_THAN", "0"))));
        StrategyRuleFactory.CompiledStrategy compiled = StrategyRuleFactory.compile(def, series);

        BacktestReportResponse report = BacktestEngine.run("T", "T", series,
                compiled.entryRule(), compiled.exitRule(), compiled.unstableBars(), new BigDecimal("1000"));

        // 10 units: equity 1000, 1200, 600, 800 -> max drawdown (1200-600)/1200 = 50%
        assertThat(report.getMaxDrawdownPercent()).isEqualByComparingTo("50");
        assertThat(report.getTotalReturnPercent()).isEqualByComparingTo("-20");
        assertThat(report.getLosingTrades()).isEqualTo(1);
    }

    @Test
    void buysFractionalUnitsWhenPriceExceedsCash() {
        assertThat(BacktestEngine.unitsAffordable(new BigDecimal("100"), new BigDecimal("40000")))
                .isEqualByComparingTo("0.0025");
        assertThat(BacktestEngine.unitsAffordable(new BigDecimal("1000"), new BigDecimal("300")))
                .isEqualByComparingTo("3");
    }

    @Test
    void ignoresSignalsDuringIndicatorWarmUp() {
        // SMA(3) has no meaningful value for the first two bars.
        BarSeries series = series(1, 1, 1, 5, 5);
        InternalStrategyConditionResponse priceAboveSma = new InternalStrategyConditionResponse(
                null, "PRICE", Map.of(), "GREATER_THAN", "INDICATOR", "SMA", Map.of("period", "3"));
        InternalStrategyResponse def = strategy(new InternalStrategyRuleResponse(1L, "BUY", List.of(priceAboveSma)));
        StrategyRuleFactory.CompiledStrategy compiled = StrategyRuleFactory.compile(def, series);

        assertThat(compiled.unstableBars()).isEqualTo(3);
        BacktestReportResponse report = BacktestEngine.run("T", "T", series,
                compiled.entryRule(), compiled.exitRule(), compiled.unstableBars(), new BigDecimal("100"));
        assertThat(report.getTrades()).hasSize(1);
        assertThat(report.getTrades().get(0).getEntryDate()).isEqualTo("2024-01-04");
    }

    @Test
    void rejectsStrategiesWithoutBuyRule() {
        InternalStrategyResponse def = strategy(
                new InternalStrategyRuleResponse(1L, "SELL", List.of(priceVs("GREATER_THAN", "1"))));
        assertThatThrownBy(() -> StrategyRuleFactory.compile(def, series(1, 2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("BUY");
    }
}
