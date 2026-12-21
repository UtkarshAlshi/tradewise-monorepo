package com.tradewise.backtestingservice.engine;

import com.tradewise.backtestingservice.dto.response.BacktestReportResponse;
import com.tradewise.backtestingservice.dto.response.BacktestReportResponse.EquityPoint;
import com.tradewise.backtestingservice.dto.response.BacktestReportResponse.TradeResult;
import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseTradingRecord;
import org.ta4j.core.Rule;
import org.ta4j.core.TradingRecord;
import org.ta4j.core.num.DecimalNum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Long-only, cash-based simulation of an entry/exit rule pair on daily bars.
 * <ul>
 *     <li>Orders fill at the bar's close price.</li>
 *     <li>On entry the whole available cash is invested (whole units when at least one unit is
 *     affordable, fractional otherwise), so returns compound across trades.</li>
 *     <li>No signals are taken during the indicator warm-up period ({@code unstableBars}).</li>
 *     <li>A position still open on the last bar is closed at that bar's close.</li>
 * </ul>
 * Stateless and side-effect free, so it is unit-testable without any service running.
 */
public final class BacktestEngine {

    private static final int MONEY_SCALE = 2;
    private static final int QTY_SCALE = 6;
    private static final int MAX_EQUITY_POINTS = 500;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private BacktestEngine() {
    }

    public static BacktestReportResponse run(String strategyName,
                                             String symbol,
                                             BarSeries series,
                                             Rule entryRule,
                                             Rule exitRule,
                                             int unstableBars,
                                             BigDecimal initialCash) {
        if (series.isEmpty()) {
            throw new IllegalArgumentException("No bars to backtest");
        }

        TradingRecord record = new BaseTradingRecord();
        BigDecimal cash = initialCash;
        BigDecimal quantity = BigDecimal.ZERO;
        BigDecimal entryPrice = null;
        String entryDate = null;
        int barsInMarket = 0;

        BigDecimal peakEquity = initialCash;
        BigDecimal maxDrawdown = BigDecimal.ZERO;

        List<TradeResult> trades = new ArrayList<>();
        List<EquityPoint> equityCurve = new ArrayList<>();

        int begin = series.getBeginIndex();
        int end = series.getEndIndex();
        int firstTradableIndex = begin + Math.max(0, unstableBars);

        for (int i = begin; i <= end; i++) {
            BigDecimal close = closeAt(series, i);
            String date = dateAt(series, i);
            boolean inMarket = quantity.signum() > 0;
            boolean tradable = i >= firstTradableIndex && close.signum() > 0;

            if (tradable && !inMarket && entryRule.isSatisfied(i, record)) {
                BigDecimal units = unitsAffordable(cash, close);
                if (units.signum() > 0) {
                    record.enter(i, DecimalNum.valueOf(close), DecimalNum.valueOf(units));
                    quantity = units;
                    cash = cash.subtract(units.multiply(close));
                    entryPrice = close;
                    entryDate = date;
                    inMarket = true;
                }
            } else if (tradable && inMarket && exitRule.isSatisfied(i, record)) {
                record.exit(i, DecimalNum.valueOf(close), DecimalNum.valueOf(quantity));
                cash = cash.add(quantity.multiply(close));
                trades.add(trade(entryDate, entryPrice, date, close, quantity, false));
                quantity = BigDecimal.ZERO;
                inMarket = false;
            }

            if (inMarket) {
                barsInMarket++;
            }

            BigDecimal equity = cash.add(quantity.multiply(close));
            if (equity.compareTo(peakEquity) > 0) {
                peakEquity = equity;
            } else if (peakEquity.signum() > 0) {
                BigDecimal drawdown = peakEquity.subtract(equity)
                        .divide(peakEquity, 8, RoundingMode.HALF_UP);
                if (drawdown.compareTo(maxDrawdown) > 0) {
                    maxDrawdown = drawdown;
                }
            }
            equityCurve.add(new EquityPoint(date, money(equity), close));
        }

        boolean closedAtEnd = false;
        if (quantity.signum() > 0) {
            BigDecimal lastClose = closeAt(series, end);
            record.exit(end, DecimalNum.valueOf(lastClose), DecimalNum.valueOf(quantity));
            cash = cash.add(quantity.multiply(lastClose));
            trades.add(trade(entryDate, entryPrice, dateAt(series, end), lastClose, quantity, true));
            closedAtEnd = true;
        }

        BigDecimal finalEquity = cash;
        BigDecimal pnl = finalEquity.subtract(initialCash);
        long wins = trades.stream().filter(t -> t.getProfitLoss().signum() > 0).count();

        BigDecimal firstClose = closeAt(series, begin);
        BigDecimal lastClose = closeAt(series, end);
        BigDecimal buyAndHold = firstClose.signum() > 0
                ? lastClose.subtract(firstClose).divide(firstClose, 8, RoundingMode.HALF_UP).multiply(HUNDRED)
                : BigDecimal.ZERO;

        int totalBars = end - begin + 1;

        return BacktestReportResponse.builder()
                .strategyName(strategyName)
                .symbol(symbol)
                .startDate(dateAt(series, begin))
                .endDate(dateAt(series, end))
                .barsAnalyzed(totalBars)
                .initialCash(money(initialCash))
                .finalEquity(money(finalEquity))
                .totalTrades(trades.size())
                .winningTrades((int) wins)
                .losingTrades((int) trades.stream().filter(t -> t.getProfitLoss().signum() < 0).count())
                .totalProfitLoss(money(pnl))
                .totalReturnPercent(percent(pnl.divide(initialCash, 8, RoundingMode.HALF_UP).multiply(HUNDRED)))
                .winRatePercent(trades.isEmpty() ? BigDecimal.ZERO.setScale(MONEY_SCALE)
                        : percent(BigDecimal.valueOf(wins).multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(trades.size()), 8, RoundingMode.HALF_UP)))
                .maxDrawdownPercent(percent(maxDrawdown.multiply(HUNDRED)))
                .buyAndHoldReturnPercent(percent(buyAndHold))
                .exposurePercent(percent(BigDecimal.valueOf(barsInMarket).multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(totalBars), 8, RoundingMode.HALF_UP)))
                .openPositionClosedAtEnd(closedAtEnd)
                .warmupBars(Math.min(unstableBars, totalBars))
                .trades(trades)
                .equityCurve(downsample(equityCurve))
                .build();
    }

    static BigDecimal unitsAffordable(BigDecimal cash, BigDecimal price) {
        if (cash.signum() <= 0 || price.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal whole = cash.divide(price, 0, RoundingMode.DOWN);
        if (whole.signum() > 0) {
            return whole;
        }
        // Price above available cash (e.g. crypto): buy a fraction instead of skipping the signal.
        return cash.divide(price, QTY_SCALE, RoundingMode.DOWN);
    }

    private static TradeResult trade(String entryDate, BigDecimal entryPrice, String exitDate,
                                     BigDecimal exitPrice, BigDecimal quantity, boolean closedAtEnd) {
        BigDecimal pnl = exitPrice.subtract(entryPrice).multiply(quantity);
        BigDecimal returnPercent = exitPrice.subtract(entryPrice)
                .divide(entryPrice, 8, RoundingMode.HALF_UP).multiply(HUNDRED);
        return new TradeResult(entryDate, entryPrice, exitDate, exitPrice,
                quantity.stripTrailingZeros(), money(pnl), percent(returnPercent), closedAtEnd);
    }

    private static List<EquityPoint> downsample(List<EquityPoint> points) {
        if (points.size() <= MAX_EQUITY_POINTS) {
            return points;
        }
        List<EquityPoint> sampled = new ArrayList<>(MAX_EQUITY_POINTS);
        double step = (points.size() - 1) / (double) (MAX_EQUITY_POINTS - 1);
        for (int i = 0; i < MAX_EQUITY_POINTS; i++) {
            sampled.add(points.get((int) Math.round(i * step)));
        }
        return sampled;
    }

    private static BigDecimal closeAt(BarSeries series, int index) {
        return new BigDecimal(series.getBar(index).getClosePrice().toString());
    }

    private static String dateAt(BarSeries series, int index) {
        return series.getBar(index).getEndTime().toLocalDate().toString();
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal percent(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
