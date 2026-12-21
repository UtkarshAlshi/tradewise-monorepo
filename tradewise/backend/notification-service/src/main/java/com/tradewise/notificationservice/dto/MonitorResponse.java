package com.tradewise.notificationservice.dto;

import com.tradewise.notificationservice.model.StrategyMonitor;

import java.time.LocalDateTime;
import java.util.UUID;

public record MonitorResponse(
        Long id,
        UUID strategyId,
        String strategyName,
        String symbol,
        boolean active,
        String lastSignal,
        LocalDateTime lastTriggeredAt,
        LocalDateTime createdAt,
        /** Price bars collected so far for this symbol; indicators need enough history to evaluate. */
        int barsCollected,
        int barsRequired
) {
    public static MonitorResponse of(StrategyMonitor monitor, int barsCollected, int barsRequired) {
        return new MonitorResponse(
                monitor.getId(),
                monitor.getStrategyId(),
                monitor.getStrategyName(),
                monitor.getSymbol(),
                monitor.isActive(),
                monitor.getLastSignal(),
                monitor.getLastTriggeredAt(),
                monitor.getCreatedAt(),
                barsCollected,
                barsRequired
        );
    }
}
