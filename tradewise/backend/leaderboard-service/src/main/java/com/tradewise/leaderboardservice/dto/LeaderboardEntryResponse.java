package com.tradewise.leaderboardservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LeaderboardEntryResponse {
    private int rank;
    private String portfolioName;
    /** Masked owner email, e.g. "ut***@gmail.com". Full emails are never exposed to other users. */
    private String userEmail;
    private BigDecimal totalReturnPercent;
    private BigDecimal totalInvested;
    private BigDecimal marketValue;
    private int assetCount;
    /** True when the requesting user owns this portfolio. */
    private boolean currentUser;
}
