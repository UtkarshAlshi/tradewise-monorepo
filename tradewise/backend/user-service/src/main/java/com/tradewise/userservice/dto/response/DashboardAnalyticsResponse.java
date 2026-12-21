package com.tradewise.userservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardAnalyticsResponse {
    /** Current market value of all holdings (falls back to cost when no live price is known). */
    private double totalBalance;
    /** Total amount paid for all holdings. */
    private double totalInvested;
    /** totalBalance - totalInvested. */
    private double unrealizedProfitLoss;
    /** Unrealized P/L as a percentage of the amount invested. */
    private double balanceChangePercent;
    private int totalStrategies;
    private int activeStrategies;
    private int pausedStrategies;
    private int totalPortfolios;
    private int totalAssets;
    private int unreadNotifications;
    /** Number of holdings valued with a live market price (others use their purchase price). */
    private int pricedAssets;
    private List<PortfolioGrowthPoint> portfolioGrowth;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PortfolioGrowthPoint {
        /** Month in yyyy-MM format. */
        private String date;
        /** Cumulative capital invested up to and including this month. */
        private double value;
    }
}
