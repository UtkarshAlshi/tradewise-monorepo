package com.tradewise.backtestingservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BacktestReportResponse {
    private String strategyName;
    private String symbol;
    /** First and last trading day actually simulated (yyyy-MM-dd). */
    private String startDate;
    private String endDate;
    private int barsAnalyzed;
    /** Bars at the start of the series ignored for signals while indicators warm up. */
    private int warmupBars;

    private BigDecimal initialCash;
    private BigDecimal finalEquity;

    private int totalTrades;
    private int winningTrades;
    private int losingTrades;
    private BigDecimal totalProfitLoss;
    private BigDecimal totalReturnPercent;
    private BigDecimal winRatePercent;
    private BigDecimal maxDrawdownPercent;
    /** Return of simply buying on the first bar and holding to the last one. */
    private BigDecimal buyAndHoldReturnPercent;
    /** Share of bars during which a position was open. */
    private BigDecimal exposurePercent;
    private boolean openPositionClosedAtEnd;

    @Builder.Default
    private List<TradeResult> trades = new ArrayList<>();

    @Builder.Default
    private List<EquityPoint> equityCurve = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TradeResult {
        private String entryDate;
        private BigDecimal entryPrice;
        private String exitDate;
        private BigDecimal exitPrice;
        private BigDecimal quantity;
        private BigDecimal profitLoss;
        private BigDecimal returnPercent;
        /** True when the position was force-closed on the last bar rather than by a SELL rule. */
        private boolean closedAtEnd;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquityPoint {
        private String date;
        private BigDecimal equity;
        private BigDecimal close;
    }
}
