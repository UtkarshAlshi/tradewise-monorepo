package com.tradewise.notificationservice.dto;

import com.tradewise.notificationservice.model.Notification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationResponse(
        Long id,
        String type,
        String message,
        String symbol,
        UUID strategyId,
        Long monitorId,
        String signal,
        BigDecimal price,
        boolean read,
        LocalDateTime createdAt
) {
    public static NotificationResponse of(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getSymbol(), n.getStrategyId(),
                n.getMonitorId(), n.getSignal(), n.getPrice(), n.isRead(), n.getCreatedAt());
    }
}
